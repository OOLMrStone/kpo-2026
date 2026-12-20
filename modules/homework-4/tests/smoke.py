"""Run against a dedicated Compose project. Stops and restarts its containers."""
import json
import os
import subprocess
import time
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
from decimal import Decimal
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen
from uuid import uuid4

DIRECTORY = Path(__file__).resolve().parents[1]
BASE = f"http://127.0.0.1:{os.getenv('VYSHMARKET_PORT', '8080')}"
USER = f"smoke-{uuid4()}"


def compose(*args):
    return subprocess.check_output(
        ["docker", "compose", *args], cwd=DIRECTORY, text=True, timeout=90
    ).strip()


def sql(service, statement):
    return compose("exec", "-T", f"{service}-db", "psql", "-XAt", "-v", "ON_ERROR_STOP=1",
                   "-U", service, "-d", service, "-c", statement)


def api(method, path, status=200, data=None, user=USER):
    headers = {"Content-Type": "application/json"}
    if user is not None:
        headers["X-User-Id"] = user
    body = json.dumps(data).encode() if data is not None else None
    request = Request(BASE + path, data=body, headers=headers, method=method)
    try:
        response = urlopen(request, timeout=5)
    except HTTPError as error:
        response = error
    with response:
        payload = response.read()
        assert response.code == status, (method, path, response.code, status, payload)
        return json.loads(payload, parse_float=Decimal) if payload else None


def wait_for(predicate, timeout=35):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if result := predicate():
            return result
        time.sleep(0.25)
    raise AssertionError(f"Timed out waiting for {predicate}")


@contextmanager
def stopped(service):
    compose("stop", service)
    try:
        yield
    finally:
        compose("start", service)


def top_up(amount, *, user=USER, status=200):
    return api("POST", "/api/accounts/top-up", status, {"amount": amount}, user)


def balance(user=USER):
    return api("GET", "/api/accounts/balance", user=user)["balance"]


def status(order_id, user=USER):
    return api("GET", f"/api/orders/{order_id}", user=user)["status"]


def order(amount, *, status=201, user=USER, description="Smoke"):
    result = api("POST", "/api/orders", status, {"amount": amount, "description": description}, user)
    if status == 201:
        assert result["status"] == "NEW", result
        return result["id"]
    return result


def terminal_status(order_id, user=USER):
    def read():
        value = status(order_id, user)
        return value if value != "NEW" else None
    return wait_for(read)


def published(order_id):
    return sql("orders", f"SELECT published_at IS NOT NULL FROM outbox WHERE order_id = '{order_id}'") == "t"


def test_api():
    api("GET", "/api/orders", 400, user=None)
    api("GET", "/api/accounts/balance", 400, user="invalid user")
    api("GET", "/api/accounts/balance", 404)
    top_up("1", status=404)
    assert api("POST", "/api/accounts", 201)["balance"] == 0
    api("POST", "/api/accounts", 409)
    for invalid in ("0", "-1", "0.001", "10000000000000000"):
        top_up(invalid, status=400)
        order(invalid, status=400)
    order("0.30", description="A\ud800B", status=400)

    assert top_up("0.30")["balance"] == Decimal("0.30")
    assert terminal_status(order("0.31")) == "CANCELLED"
    assert balance() == Decimal("0.30")
    paid = order("0.30")
    assert terminal_status(paid) == "FINISHED"
    assert balance() == 0
    assert {row["status"] for row in api("GET", "/api/orders")} == {"FINISHED", "CANCELLED"}

    other = f"{USER}-x"
    assert api("GET", "/api/orders", user=other) == []
    api("GET", f"/api/orders/{paid}", 404, user=other)
    assert terminal_status(order("0.01", user=other), user=other) == "CANCELLED"
    api("POST", "/api/accounts", 201, user=other)
    maximum = Decimal("9999999999999999.99")
    assert top_up(str(maximum), user=other)["balance"] == maximum
    top_up("0.01", status=409, user=other)
    assert balance(other) == maximum


def test_recovery():
    top_up("20")
    with stopped("rabbitmq"):
        pending = order("3")
        assert status(pending) == "NEW"
        assert not published(pending)
        assert balance() == 20
    assert terminal_status(pending) == "FINISHED"
    assert balance() == 17

    with stopped("payments"):
        queued = order("2")
        wait_for(lambda: published(queued))
        assert status(queued) == "NEW"
        compose("restart", "rabbitmq")
    assert terminal_status(queued) == "FINISHED"
    assert balance() == 15

    sql("orders", f"UPDATE outbox SET published_at = NULL WHERE order_id = '{pending}'")
    wait_for(lambda: published(pending))
    assert terminal_status(order("1")) == "FINISHED"
    assert balance() == 14
    assert sql("payments", f"SELECT count(*) FROM payment_inbox WHERE order_id = '{pending}'") == "1"

    # A failure when writing the result must roll back even a successful debit.
    constraint = "smoke_reject_" + uuid4().hex[:12]
    with stopped("rabbitmq"):
        pending = order("4")
        sql("payments", f"ALTER TABLE outbox ADD CONSTRAINT {constraint} "
                        f"CHECK (order_id <> '{pending}') NOT VALID")
    try:
        wait_for(lambda: constraint in compose("logs", "--no-color", "--tail", "100", "payments"))
        assert status(pending) == "NEW"
        assert balance() == 14
        other = f"{USER}-b"
        assert terminal_status(order("0.01", user=other), user=other) == "CANCELLED"
        assert status(pending) == "NEW"
    finally:
        sql("payments", f"ALTER TABLE outbox DROP CONSTRAINT {constraint}")
    assert terminal_status(pending) == "FINISHED"
    assert balance() == 10


def test_inbox_requeue():
    user = f"{USER}-q"
    constraint = "smoke_inbox_" + uuid4().hex[:12]
    with stopped("rabbitmq"):
        pending = order("1", user=user)
        sql("payments", f"ALTER TABLE payment_inbox ADD CONSTRAINT {constraint} "
                        f"CHECK (order_id <> '{pending}') NOT VALID")
    try:
        wait_for(lambda: "Delivery retries exhausted; requeue the message"
                 in compose("logs", "--no-color", "--tail", "100", "payments"))
        assert status(pending, user) == "NEW"
        assert sql("payments", f"SELECT count(*) FROM payment_inbox WHERE order_id = '{pending}'") == "0"
    finally:
        sql("payments", f"ALTER TABLE payment_inbox DROP CONSTRAINT {constraint}")
    assert terminal_status(pending, user) == "CANCELLED"


def test_unroutable_event():
    user = f"{USER}-r"
    api("POST", "/api/accounts", 201, user=user)
    top_up("2", user=user)
    with stopped("payments"):
        compose("exec", "-T", "rabbitmq", "rabbitmqctl", "delete_queue",
                "payment.requested", "--if-empty", "--if-unused")
        pending = order("1", user=user)
        wait_for(lambda: any(
            f"Cannot publish payment.requested for {pending}" in line and "Broker did not accept" in line
            for line in compose("logs", "--no-color", "--tail", "100", "orders").splitlines()
        ))
        assert not published(pending)
        assert status(pending, user) == "NEW"
    assert terminal_status(pending, user) == "FINISHED"
    assert balance(user) == 1


def test_concurrency():
    with ThreadPoolExecutor(max_workers=12) as pool:
        list(pool.map(top_up, ["0.01"] * 20))
        assert balance() == Decimal("10.20")
        mixed = []
        credits = []
        for _ in range(20):
            mixed.append(pool.submit(order, "0.10"))
            credits.append(pool.submit(top_up, "0.05"))
        for credit in credits:
            credit.result()
        assert all(terminal_status(task.result()) == "FINISHED" for task in mixed)
        assert balance() == Decimal("9.20")

        orders = list(pool.map(order, ["0.92"] * 20))
        statuses = list(pool.map(terminal_status, orders))
        assert statuses.count("FINISHED") == 10 and statuses.count("CANCELLED") == 10, statuses
        assert balance() == 0


if __name__ == "__main__":
    if not os.getenv("COMPOSE_PROJECT_NAME") or os.environ["COMPOSE_PROJECT_NAME"] == "vyshmarket":
        raise SystemExit("Set COMPOSE_PROJECT_NAME to a dedicated test project before running this script.")
    test_api()
    print("API and money boundaries: OK", flush=True)
    test_recovery()
    print("Broker outage, durable queues, replay, and transaction rollback: OK", flush=True)
    test_inbox_requeue()
    print("Consumer requeues when the inbox write fails: OK", flush=True)
    test_unroutable_event()
    print("Unroutable messages stay in the outbox: OK", flush=True)
    compose("up", "--wait", "--wait-timeout", "45", "--no-deps", "--scale", "payments=2", "payments")
    try:
        test_concurrency()
        print("Concurrent credits and debits with two Payments instances: OK", flush=True)
    finally:
        compose("up", "--wait", "--wait-timeout", "45", "--no-deps", "--scale", "payments=1", "payments")
