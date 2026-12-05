package scratch

import arch4s.lang.*

object Ids:
  opaque type UserId = String

class TheClassMacroTest extends munit.FunSuite:

  test("theClass[T] computes the model name at compile time - no ClassTag needed") {
    assertEquals(theClass[String].className.value, "java.lang.String")
    assertEquals(theClass[Int].className.value, "scala.Int")
    assertEquals(theClass[Array[String]].className.value, "scala.Array")
    assertEquals(theClass[Ids.type].className.value, "scratch.Ids")
    assertEquals(theClass[List[Int]].className.value, "scala.collection.immutable.List")
  }

  test("theClass[T] keeps opaque types' own name (ClassTag would erase them)") {
    assertEquals(theClass[Ids.UserId].className.value, "scratch.Ids.UserId")
  }

  test("theClass[Foo[A]] with an abstract A falls back to the runtime-aware TypeName (erased) name") {
    def generic[A: hearth.typename.TypeName]: arch4s.lang.ClassRoot = theClass[List[A]]
    assertEquals(generic[String].className.value, "scala.collection.immutable.List")

    def genericRoot[A: hearth.typename.TypeName]: arch4s.lang.ClassRoot = theClass[A]
    assertEquals(genericRoot[Int].className.value, "scala.Int")
  }

  test("the runtime TypeName fallback prints opaque types correctly (ClassTag would erase them)") {
    def opaque[A: hearth.typename.TypeName]: String = theClass[A].className.value
    assertEquals(opaque[Ids.UserId], "scratch.Ids.UserId")
  }

  test("rules built in a foreach over a collection work") {
    val roots = List(theClass[String], theClass"java.util.ArrayList")
    val names = roots.map(_.className.value)
    assertEquals(names, List("java.lang.String", "java.util.ArrayList"))
  }

  test(
    "theClass[A] with a bare abstract A still compiles (Hearth derives a TypeName), but needs a given for a meaningful name"
  ) {
    import scala.compiletime.testing.typeCheckErrors
    // without a `using TypeName[A]`, Hearth's auto-derived instance prints the abstract name - compiles, but
    // matches nothing; with the context bound (see the tests above) the caller's concrete name is used
    assert(typeCheckErrors("""
      import arch4s.lang.*
      def fallback[A] = theClass[A]
    """).isEmpty)
  }
end TheClassMacroTest
