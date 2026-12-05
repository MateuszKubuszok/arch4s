package arch4s.lang

import arch4s.core.*

/** Fixture class for ClassTag-based selectors: its ClassTag name is `arch4s.lang.Widget`. */
class Widget

class DslNamesTest extends munit.FunSuite:
  private def cls(pkg: String, name: String, deps: String*): ScalaClass =
    val ref = ClassRef(s"$pkg.$name")
    ScalaClass(
      ref,
      pkg,
      Set.empty,
      Nil,
      Nil,
      Nil,
      deps.map(t => Dependency(ref, None, ClassRef(t), DepKind.Call)).toList
    )

  private val widget = cls("arch4s.lang", "Widget")
  private val service = cls("com.myapp.service", "UserService", "arch4s.lang.Widget")
  private val web = cls("com.myapp.web", "WebController", "com.myapp.service.UserService")
  private val model = ScalaClasses(List(widget, service, web))

  test("theClass[T] via ClassTag restricts the rule to that class") {
    val ok = theClass[Widget].should:
      not(access(classes in Package("com.myapp..")))
    ok.check(model) // widget has no deps
    val badWidget = widget.copy(dependencies =
      List(Dependency(widget.ref, None, ClassRef("com.myapp.service.UserService"), DepKind.Call))
    )
    val bad = ScalaClasses(List(badWidget, service, web))
    val err = intercept[Arch4sAssertionError](ok.check(bad))
    assert(err.getMessage.contains("arch4s.lang.Widget"), err.getMessage)
  }

  test("theClass[T] works as a selector too (single name for root and selector)") {
    val sel: ClassSelector = theClass[Widget]
    assert(sel.matchesClass(widget))
    assert(!sel.matchesClass(service))
    val rule = classes.should:
      in(Package("com.myapp..web")):
        not(access(theClass[Widget]))
    rule.check(model) // web does not access widget
    val badWeb = web.copy(dependencies = List(Dependency(web.ref, None, ClassRef("arch4s.lang.Widget"), DepKind.Call)))
    val err = intercept[Arch4sAssertionError](rule.check(ScalaClasses(List(widget, service, badWeb))))
    assert(err.getMessage.contains("arch4s.lang.Widget"), err.getMessage)
  }

  test("in with runtime-validated Package / TypeName") {
    val inService = classes in Package("com.myapp..service")
    assert(inService.matchesClass(service))
    assert(!inService.matchesClass(web))
    val webOnly = classes in TypeName("com.myapp.web.WebController")
    assert(webOnly.matchesClass(web))
    assert(!webOnly.matchesClass(service))
    intercept[IllegalArgumentException](Package("com...x"))
    intercept[IllegalArgumentException](TypeName("com..Foo"))
  }

  test("theClass[T] translates primitives and arrays to their model names") {
    // a class depending on scala.Int / scala.Array, as the importer would record them
    val withPrim = web.copy(dependencies =
      web.dependencies ++ List(
        Dependency(web.ref, None, ClassRef("scala.Int"), DepKind.TypeReference),
        Dependency(web.ref, None, ClassRef("scala.Array"), DepKind.TypeReference)
      )
    )
    val m = ScalaClasses(List(widget, service, withPrim))
    val rule = classes.should:
      in(Package("com.myapp..web")):
        not(access((theClass[Int]: ClassSelector) or (theClass[Array[String]]: ClassSelector)))
    val Left(violations) = rule.checkEither(m)
    assert(violations.violations.exists(_.description.contains("scala.Int")), violations.violations.mkString)
    assert(violations.violations.exists(_.description.contains("scala.Array")), violations.violations.mkString)
  }

  test("checkEither is the non-throwing variant of check") {
    val rule = classes.should:
      in(Package("com.myapp..web")):
        not(access(classes in Package("com.myapp..service")))
    // web -> service exists, so the rule is violated: Left with non-empty violations, no throw
    val Left(violations) = rule.checkEither(model)
    assert(violations.violations.nonEmpty)
    assert(violations.violations.exists(_.description.contains("com.myapp.service.UserService")))
    // a passing rule gives Right(())
    val ok = classes.should:
      in(Package("com.myapp..web")):
        not(access(classes in Package("com.myapp..infra")))
    assertEquals(ok.checkEither(model), Right(()))
    // empty-should also lands in Left
    val empty = classes.should:
      in(Package("com.nonexistent..")):
        not(access(classes in Package("com.myapp..")))
    val Left(emptyViolations) = empty.checkEither(model)
    assert(emptyViolations.violations.exists(_.description.contains("applied to no classes")))
  }
end DslNamesTest
