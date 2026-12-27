// emits src/waqt/TestData.java from the JS examples and tests (so nothing is retyped by hand)
const AG = require('/home/claude/work/waqt/t_load.js');
const J = s => JSON.stringify(s == null ? '' : s).split(String.fromCharCode(0x2028)).join('\\u2028').split(String.fromCharCode(0x2029)).join('\\u2029');
const arr = a => 'new String[]{' + (a || []).map(J).join(', ') + '}';
let o = `package waqt;\n\nimport java.util.*;\n\n/** GENERATED from the JavaScript project (tools/gen_testdata.js): built-in library programs and the test cases. */\nfinal class TestData {\n    private TestData() {}\n\n`;
o += `    static final List<Example> EXAMPLES = new ArrayList<>();\n    static final List<TestCase> TESTS = new ArrayList<>();\n    static {\n`;
AG.EXAMPLES.forEach(e => { o += `        EXAMPLES.add(new Example(${J(e.id)}, ${J(e.group)}, ${J(e.title)}, ${J(e.desc)}, ${J(e.code)}, ${arr(e.tags)}, ${J(e.err || '')}, ${arr(e.out)}, ${e.slots == null ? -1 : e.slots}));\n`; });
AG.TESTS.forEach(t => { o += `        TESTS.add(new TestCase(${J(t.name)}, ${J(t.src)}, ${J(t.expect)}, ${arr(t.out)}, ${J(t.group)}, ${t.slots == null ? -1 : t.slots}, ${J(t.msg)}, ${t.exactly == null ? -1 : t.exactly}));\n`; });
o += `    }\n}\n`;
require('fs').writeFileSync('/home/claude/work/waqt_java/src/waqt/TestData.java', o);
console.log(AG.EXAMPLES.length + ' examples, ' + AG.TESTS.length + ' tests');
