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

  test("aClass[T] selector via ClassTag matches exactly that class") {
    val sel = aClass[Widget]
    assert(sel.matchesClass(widget))
    assert(!sel.matchesClass(service))
    val rule = classes.should:
      in(Package("com.myapp..web")):
        not(access(aClass[Widget]))
    rule.check(model) // web does not access widget
    val badWeb = web.copy(dependencies = List(Dependency(web.ref, None, ClassRef("arch4s.lang.Widget"), DepKind.Call)))
    val err = intercept[Arch4sAssertionError](rule.check(ScalaClasses(List(widget, service, badWeb))))
    assert(err.getMessage.contains("arch4s.lang.Widget"), err.getMessage)
  }

  test("in with runtime-validated Package / ClassName") {
    val inService = classes in Package("com.myapp..service")
    assert(inService.matchesClass(service))
    assert(!inService.matchesClass(web))
    val webOnly = classes in ClassName("com.myapp.web.WebController")
    assert(webOnly.matchesClass(web))
    assert(!webOnly.matchesClass(service))
    intercept[IllegalArgumentException](Package("com...x"))
    intercept[IllegalArgumentException](ClassName("com..Foo"))
  }
end DslNamesTest
