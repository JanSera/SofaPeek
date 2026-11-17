package com.example.keepaneyetv.crash

interface CrashReporter {
    fun log(msg: String)
    fun record(t: Throwable)
}
