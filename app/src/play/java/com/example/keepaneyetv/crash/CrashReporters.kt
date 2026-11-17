package com.example.keepaneyetv.crash

object CrashReporters {
    val instance: CrashReporter = object : CrashReporter {
        override fun log(msg: String) = Unit
        override fun record(t: Throwable) = Unit
    }
}
