package app.sofapeek.crash

interface CrashReporter {
    fun log(msg: String)
    fun record(t: Throwable)
}
