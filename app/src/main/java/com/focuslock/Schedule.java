package com.focuslock;

/** Pure timing maths: study, break, study ... ending with a study block. */
final class Schedule {
    static final class State {
        final boolean active, onBreak; final int session; final long leftMs;
        State(boolean active, boolean onBreak, int session, long leftMs) {
            this.active = active; this.onBreak = onBreak; this.session = session; this.leftMs = leftMs;
        }
    }
    static long totalMs(int study, int brk, int sessions) {
        return (study * (long) sessions + brk * (long) (sessions - 1)) * 60000L;
    }
    static State at(long elapsed, int study, int brk, int sessions) {
        if (sessions < 1 || elapsed >= totalMs(study, brk, sessions)) return new State(false, false, 0, 0);
        long s = study * 60000L, b = brk * 60000L, cycle = s + b;
        int i = (int) (elapsed / cycle);
        long in = elapsed % cycle;
        return in < s ? new State(true, false, i + 1, s - in) : new State(true, true, i + 1, cycle - in);
    }
}
