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

  test("theClass[Foo[A]] with an abstract A falls back to the runtime ClassTag (erased) name") {
    def generic[A: scala.reflect.ClassTag]: arch4s.lang.ClassRoot = theClass[List[A]]
    assertEquals(generic[String].className.value, "scala.collection.immutable.List")

    def genericRoot[A: scala.reflect.ClassTag]: arch4s.lang.ClassRoot = theClass[A]
    assertEquals(genericRoot[Int].className.value, "scala.Int")
  }

  test("rules built in a foreach over a collection work") {
    val roots = List(theClass[String], theClass"java.util.ArrayList")
    val names = roots.map(_.className.value)
    assertEquals(names, List("java.lang.String", "java.util.ArrayList"))
  }

  test("theClass[T] with an abstract A and no ClassTag is a compile error, not a silent value") {
    import scala.compiletime.testing.typeCheckErrors
    val errors = typeCheckErrors("""
      import arch4s.lang.*
      def broken[A] = theClass[A]
    """)
    assert(errors.nonEmpty)
    assert(errors.map(_.toString).mkString("\n").contains("ClassTag"), errors.map(_.toString).mkString("\n"))
  }
end TheClassMacroTest
