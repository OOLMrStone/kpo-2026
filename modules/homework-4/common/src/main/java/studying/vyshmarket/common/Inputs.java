package studying.vyshmarket.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

public final class Inputs {
    public static final String USER_HEADER = "X-User-Id";
    public static final BigDecimal MAX_MONEY = new BigDecimal("9999999999999999.99");

    private static final Pattern USER_ID = Pattern.compile("[a-zA-Z0-9._-]{1,64}");

    private Inputs() { }

    public static String userId(String value) {
        if (value == null || !USER_ID.matcher(value).matches()) {
            throw new Invalid("X-User-Id must contain 1 to 64 letters, digits, dots, underscores or hyphens");
        }
        return value;
    }

    public static BigDecimal amount(BigDecimal value) {
        if (value == null || value.signum() <= 0 || value.compareTo(MAX_MONEY) > 0) {
            throw new Invalid("Amount must be positive and at most " + MAX_MONEY);
        }
        if (value.stripTrailingZeros().scale() > 2) {
            throw new Invalid("Amount must be a whole number of kopecks");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }

    public static final class Invalid extends IllegalArgumentException {
        public Invalid(String message) {
            super(message);
        }
    }
}
