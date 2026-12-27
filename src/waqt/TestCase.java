package waqt;

/** One test: a program and what must happen when it is compiled. */
public final class TestCase {
    public final String name, src, expect, group, msg; public final String[] out; public final int slots, exactly;
    TestCase(String name, String src, String expect, String[] out, String group, int slots, String msg, int exactly) {
        this.name = name; this.src = src; this.expect = expect; this.out = out; this.group = group; this.slots = slots; this.msg = msg; this.exactly = exactly;
    }
}
