rootProject.name = "kpo-2026"

include("modules:practise-1")
include("modules:practise-2")
include("modules:homework-1")

include("modules:homework-2")

// Each homework's Docker build copies only its own sources.
if (file("modules/homework-3").isDirectory) {
    include("modules:homework-3:gateway", "modules:homework-3:store", "modules:homework-3:analyze")
    include("modules:homework-3:contract")
}

if (file("modules/homework-4").isDirectory) {
    include("modules:homework-4:common", "modules:homework-4:orders", "modules:homework-4:payments")
}
