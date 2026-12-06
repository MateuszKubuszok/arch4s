package scratch

import arch4s.lang.*

/** Regression test: with a single `import arch4s.lang.*`, the ClassTag form `theType[Foo]` and the literal
  * `theType"..."` must coexist as overloads (same for `method(...)` vs `method"..."`).
  */
class ClashTest extends munit.FunSuite:
  test("theType[T], theType\"...\", types in theType[...] and theType[...].member all coexist") {
    val a = theType[String]
    val b = theType"com.example.Foo"
    val c: TypeSelector = types in theType[String]
    val d: TypeSelector = types in theType"com.example.Foo"
    val e: arch4s.core.MethodName = theType"com.example.Foo".bar
    val f: arch4s.core.MethodName = theType[String].someMember
    val g = pkg"com.example..web"
    val h = method"com.example.Foo.bar"
    assertEquals(a.typeName.value, "java.lang.String")
    assertEquals(b.typeName.value, "com.example.Foo")
    assertEquals(e.value, "com.example.Foo.bar")
    assertEquals(f.value, "java.lang.String.someMember")
    assertEquals(g.value, "com.example..web")
    assertEquals(h.value, "com.example.Foo.bar")
  }
end ClashTest
