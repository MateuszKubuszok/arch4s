package arch4s.core

class NamesTest extends munit.FunSuite:

  test("validatePackagePattern accepts identifiers and '..' wildcards") {
    assertEquals(NameValidation.validatePackagePattern("com.example.web"), Right("com.example.web"))
    assertEquals(NameValidation.validatePackagePattern("com.example..web"), Right("com.example..web"))
    assertEquals(NameValidation.validatePackagePattern(".."), Right(".."))
    assertEquals(NameValidation.validatePackagePattern("..web"), Right("..web"))
    assertEquals(NameValidation.validatePackagePattern("com.."), Right("com.."))
    assertEquals(NameValidation.validatePackagePattern("_foo.$bar9"), Right("_foo.$bar9"))
  }

  test("validatePackagePattern rejects malformed patterns") {
    assert(NameValidation.validatePackagePattern("").isLeft)
    assert(NameValidation.validatePackagePattern("com...web").isLeft) // '...' typo
    assert(NameValidation.validatePackagePattern("9bad.web").isLeft)
    assert(NameValidation.validatePackagePattern("com.exa mple").isLeft)
    assert(NameValidation.validatePackagePattern("com.-web").isLeft)
  }

  test("validateClassName/MethodName accept dotted identifiers, reject wildcards and junk") {
    assertEquals(NameValidation.validateClassName("com.example.Foo"), Right("com.example.Foo"))
    assertEquals(NameValidation.validateClassName("Foo"), Right("Foo"))
    assert(NameValidation.validateClassName("com..Foo").isLeft)
    assert(NameValidation.validateClassName("").isLeft)
    assert(NameValidation.validateClassName("com.Foo!").isLeft)
    assertEquals(NameValidation.validateMethodName("bar"), Right("bar"))
    assertEquals(NameValidation.validateMethodName("com.example.Foo.bar"), Right("com.example.Foo.bar"))
    assert(NameValidation.validateMethodName("com..bar").isLeft)
  }

  test("opaque types: apply validates at runtime, fromString returns Either, value unwraps") {
    val p: Package = Package("com.example..web")
    assertEquals(p.value, "com.example..web")
    assert(Package.fromString("com...web").isLeft)
    intercept[IllegalArgumentException](Package("9bad"))
    val c: ClassName = ClassName("com.example.Foo")
    assertEquals(c.value, "com.example.Foo")
    val m: MethodName = MethodName("bar")
    assertEquals(m.value, "bar")
    // opaque types are distinct at compile time even though they erase to String
    val _: String = p.value
    assert(PackagePattern.matches(p.value, "com.example.app.web"))
  }

  test("ClassName.fromClassTag strips the module-class suffix") {
    assertEquals(ClassName.fromClassTag[NamesTest.Foo].value, "arch4s.core.NamesTest.Foo")
    assertEquals(ClassName.fromClassTag[NamesTest.Bar.type].value, "arch4s.core.NamesTest.Bar")
  }
end NamesTest

object NamesTest:
  class Foo
  object Bar
end NamesTest
