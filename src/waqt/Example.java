package waqt;

/** A ready-made program shown in the Library. */
public final class Example {
    public final String id, group, title, desc, code, err;     // err = "" for a valid program, else "syntax" / "semantic"
    public final String[] tags, out; public final int slots;
    Example(String id, String group, String title, String desc, String code, String[] tags, String err, String[] out, int slots) {
        this.id = id; this.group = group; this.title = title; this.desc = desc; this.code = code; this.tags = tags; this.err = err; this.out = out; this.slots = slots;
    }
    public boolean isError() { return !err.isEmpty(); }
}
