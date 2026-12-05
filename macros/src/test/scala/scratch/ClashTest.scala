package scratch

import arch4s.macros.*

/** Regression test: with a single `import arch4s.macros.*`, the ClassTag form `theClass[Foo]` and the literal
  * `theClass"..."` must coexist as overloads (same for `method(...)` vs `method"..."`).
  */
class ClashTest extends munit.FunSuite:
  test("theClass[T], theClass\"...\", classes in theClass[...] and theClass[...].member all coexist") {
    val a = theClass[String]
    val b = theClass"com.example.Foo"
    val c: ClassSelector = classes in theClass[String]
    val d: ClassSelector = classes in theClass"com.example.Foo"
    val e: arch4s.core.MethodName = theClass"com.example.Foo".bar
    val f: arch4s.core.MethodName = theClass[String].someMember
    val g = pkg"com.example..web"
    val h = method"com.example.Foo.bar"
    assertEquals(a.className.value, "java.lang.String")
    assertEquals(b.className.value, "com.example.Foo")
    assertEquals(e.value, "com.example.Foo.bar")
    assertEquals(f.value, "java.lang.String.someMember")
    assertEquals(g.value, "com.example..web")
    assertEquals(h.value, "com.example.Foo.bar")
  }
end ClashTest
