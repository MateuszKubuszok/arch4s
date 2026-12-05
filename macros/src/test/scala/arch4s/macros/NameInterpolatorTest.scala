package arch4s.macros

import arch4s.core.*

import scala.compiletime.testing.typeCheckErrors

class NameInterpolatorTest extends munit.FunSuite:

  test("pkg\"...\" produces a Package usable with PackagePattern") {
    val p: Package = pkg"com.example..web"
    assertEquals(p.value, "com.example..web")
    assert(PackagePattern.matches(p, "com.example.web"))
    assert(PackagePattern.matches(p, "com.example.app.web"))
    assert(!PackagePattern.matches(p, "com.example.infra"))
    assertEquals(pkg"..".value, "..")
    assert(PackagePattern.matches(pkg"..", "anything.at.all"))
  }

  test("typeName\"...\", theClass\"...\" and method\"...\" produce validated names") {
    val c: TypeName = typeName"com.example.Foo"
    assertEquals(c.value, "com.example.Foo")
    val cls: arch4s.lang.ClassRoot = theClass"com.example.Foo"
    assertEquals(cls.className, c)
    val m: MethodName = method"com.example.Foo.bar"
    assertEquals(m.value, "com.example.Foo.bar")
    assertEquals(method"bar".value, "bar")
  }

  test("malformed literals are compile errors, not runtime values") {
    inline def fails(inline code: String): Boolean = typeCheckErrors(code).nonEmpty

    assert(fails("""import arch4s.macros.*; val x = pkg"com...web""""), "'...' must be rejected")
    assert(fails("""import arch4s.macros.*; val x = pkg"9bad.web""""), "digit-leading segment must be rejected")
    assert(fails("""import arch4s.macros.*; val x = pkg"""""""), "empty must be rejected")
    assert(fails("""import arch4s.macros.*; val x = typeName"com..Foo""""), "wildcard in class name must be rejected")
    assert(fails("""import arch4s.macros.*; val x = typeName"com.Foo!""""), "illegal char must be rejected")
    assert(fails("""import arch4s.macros.*; val x = method"foo bar""""), "space must be rejected")
    assert(
      fails("""import arch4s.macros.*; val x = theClass"com..Foo""""),
      "wildcard in theClass literal must be rejected"
    )
    assert(
      fails("""import arch4s.macros.*; val x = theClass"9bad.Foo""""),
      "digit-leading theClass literal must be rejected"
    )
    assert(
      fails("""import arch4s.macros.*; val s = "com.x"; val x = pkg"$s""""),
      "interpolation arguments must be rejected"
    )
  }

  test("well-formed literals compile cleanly") {
    inline def compiles(inline code: String): Boolean = typeCheckErrors(code).isEmpty

    assert(compiles("""import arch4s.macros.*; val x = pkg"com.example..web""""))
    assert(compiles("""import arch4s.macros.*; val x = typeName"com.example.Foo""""))
    assert(compiles("""import arch4s.macros.*; val x = method"bar""""))
    assert(compiles("""import arch4s.macros.*; val x = theClass"com.example.Foo""""))
  }

  test("compile error message mentions the offending literal") {
    val errors = typeCheckErrors("""import arch4s.macros.*; val x = pkg"com...web"""")
    assert(errors.nonEmpty)
    val rendered = errors.map(_.toString).mkString("\n")
    assert(rendered.contains("com...web"), rendered)
  }
end NameInterpolatorTest
