package waqt;

/** The two grammar texts (final LL(1) grammar and the natural first draft). */
public final class GrammarData {
    private GrammarData() {}
    public static final String GRAMMAR_TEXT = """
# 1. Program structure
Program    -> StmtList
StmtList   -> Stmt StmtList | eps

# 2. Statements
Stmt       -> Attr AttrList ; | free day ; | clash ;

# 3. Class details (any order)
AttrList   -> Attr AttrList | eps
Attr       -> Name | day | TimeRange | room Name | by Name
Name       -> id | str

# 4. Time range
TimeRange  -> time RangeSep time
RangeSep   -> - | to
""";
    public static final String DRAFT_TEXT = """
# Natural FIRST DRAFT of Waqt (how a student would write it). It is NOT LL(1):
# it has left recursion (2) and common prefixes (3). The Lab tab fixes it step by step:
# remove left recursion, then left factor => the 18-rule LL(1) grammar's language.
Program    -> StmtList
StmtList   -> StmtList Stmt | eps
Stmt       -> AttrList ; | free day ; | clash ;
AttrList   -> AttrList Attr | Attr
Attr       -> id | str | day | TimeRange | room id | room str | by id | by str
TimeRange  -> time - time | time to time
""";
}
