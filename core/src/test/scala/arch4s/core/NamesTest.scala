package arch4s.core

class NamesTest extends munit.FunSuite:

  test("validatePackagePattern accepts identifiers and '..' wildcards") {
    assertEquals(NameValidation.validatePackagePattern("com.example.web").map(identity), Right("com.example.web"))
    assert(NameValidation.validatePackagePattern("com.example..web").isRight)
    assert(NameValidation.validatePackagePattern("..").isRight)
    assert(NameValidation.validatePackagePattern("..web").isRight)
    assert(NameValidation.validatePackagePattern("com..").isRight)
    assert(NameValidation.validatePackagePattern("_foo.$bar9").isRight)
  }

  test("validation failures expose a non-empty sorted set of NameError, not a message string") {
    val Left(errs) = NameValidation.validatePackagePattern("com...9bad")
    assert(errs.errors.nonEmpty)
    // sorted by the enum ordering
    assertEquals(errs.errors.toList, errs.errors.toList.sorted)
    assert(errs.errors.contains(NameError.TripleDot), errs.errors.toString)
    assert(errs.errors.contains(NameError.InvalidSegment("9bad")), errs.errors.toString)

    val Left(empty) = NameValidation.validatePackagePattern("")
    assertEquals(empty.errors.toList, List(NameError.Empty))

    val Left(wild) = NameValidation.validateTypeName("com..Foo")
    assertEquals(wild.errors.toList, List(NameError.WildcardNotAllowed))
  }

  test("validateTypeName accepts dotted names and generic arguments, rejects junk") {
    assert(NameValidation.validateTypeName("com.example.Foo").isRight)
    assert(NameValidation.validateTypeName("scala.collection.immutable.List[scala.Int]").isRight)
    assert(
      NameValidation.validateTypeName("scala Either [scala.Int, java.lang.String]").isLeft
    ) // spaces are invalid segments? base has space -> invalid
    assert(NameValidation.validateTypeName("com..Foo").isLeft)
    assert(NameValidation.validateTypeName("com.Foo!").isLeft)
    assert(NameValidation.validateTypeName("").isLeft)
    assert(NameValidation.validateMethodName("com.example.Foo.bar").isRight)
    assert(NameValidation.validateMethodName("com..bar").isLeft)
  }

  test("opaque types: apply validates at runtime, fromString returns structured errors, value unwraps") {
    val p: Package = Package("com.example..web")
    assertEquals(p.value, "com.example..web")
    val Left(errs) = Package.fromString("com...web")
    assert(errs.errors.contains(NameError.TripleDot))
    intercept[IllegalArgumentException](Package("9bad"))
    val t: TypeName = TypeName("com.example.Foo")
    assertEquals(t.value, "com.example.Foo")
    val m: MethodName = MethodName("bar")
    assertEquals(m.value, "bar")
    assert(PackagePattern.matches(p, "com.example.app.web"))
  }

  test("TypeName.fromClassTag: primitives, arrays, nested classes, objects") {
    assertEquals(TypeName.fromClassTag[Int].value, "scala.Int")
    assertEquals(TypeName.fromClassTag[Boolean].value, "scala.Boolean")
    assertEquals(TypeName.fromClassTag[Unit].value, "scala.Unit")
    assertEquals(TypeName.fromClassTag[String].value, "java.lang.String")
    assertEquals(TypeName.fromClassTag[Array[String]].value, "scala.Array")
    assertEquals(TypeName.fromClassTag[Array[Array[Int]]].value, "scala.Array")
    assertEquals(TypeName.fromClassTag[List[Int]].value, "scala.collection.immutable.List")
    assertEquals(TypeName.fromClassTag[NamesTest.Foo].value, "arch4s.core.NamesTest.Foo")
    assertEquals(TypeName.fromClassTag[NamesTest.Bar.type].value, "arch4s.core.NamesTest.Bar")
  }
end NamesTest

object NamesTest:
  class Foo
  object Bar
end NamesTest
