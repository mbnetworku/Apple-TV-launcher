// A tiny "is the phone still talking to us?" clock for the AirPlay receiver.
// The mirror stream thread and the time-sync thread call airplay_alive_touch() whenever the phone sends something;
// the Kotlin side asks airplay_alive_ago_ms() and drops a session that went silent (for example the phone was locked).
#include <time.h>

static volatile long long g_alive_ms = 0;

static long long now_ms(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (long long) ts.tv_sec * 1000LL + ts.tv_nsec / 1000000LL;
}

void airplay_alive_touch(void) { g_alive_ms = now_ms(); }

// Milliseconds since the phone last sent anything, or -1 if nothing has arrived yet.
long long airplay_alive_ago_ms(void) {
    long long t = g_alive_ms;
    return t == 0 ? -1 : now_ms() - t;
}
