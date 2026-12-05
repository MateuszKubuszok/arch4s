package arch4s.lang

import arch4s.core.*
import arch4s.macros.*

/** JVM-only: exercises the compile-time validated interpolators from arch4s-macros (`pkg"..."`, `typeName"..."`) in the
  * DSL.
  */
class DslMacrosTest extends munit.FunSuite:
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
  private val infra = cls("com.myapp.infra", "UserRepository")
  private val web = cls("com.myapp.web", "WebController", "com.myapp.service.UserService")
  private val model = ScalaClasses(List(widget, service, infra, web))

  test("`classes in pkg\"...\"` selector") {
    val sel: ClassSelector = classes in pkg"com.myapp..service"
    assert(sel.matchesClass(service))
    assert(!sel.matchesClass(web))
    assert((classes in pkg"com.myapp..web").matchesClass(web))
  }

  test("`in pkg\"...\"` segment verb") {
    val rule = classes.should:
      in(pkg"com.myapp..web"):
        not(access(classes in pkg"com.myapp..infra"))
    rule.check(model)
    val badWeb =
      web.copy(dependencies = List(Dependency(web.ref, None, ClassRef("com.myapp.infra.UserRepository"), DepKind.Call)))
    val err = intercept[Arch4sAssertionError](rule.check(ScalaClasses(List(widget, service, infra, badWeb))))
    assert(err.getMessage.contains("com.myapp.infra.UserRepository"), err.getMessage)
  }

  test("`classes in className\"...\"` and `in className\"...\"` segment") {
    val sel = classes in typeName"com.myapp.web.WebController"
    assert(sel.matchesClass(web))
    assert(!sel.matchesClass(service))
    val rule = classes.should:
      in(typeName"com.myapp.web.WebController"):
        not(access(classes in pkg"com.myapp..infra"))
    rule.check(model)
  }

  test("theClass[T] root and selector with ClassTag inside interpolator-based rules") {
    val rule = theClass[Widget].should:
      not(access(classes in pkg"com.myapp.."))
    rule.check(model)
    val badWidget = widget.copy(dependencies =
      List(Dependency(widget.ref, None, ClassRef("com.myapp.service.UserService"), DepKind.Call))
    )
    val err = intercept[Arch4sAssertionError](rule.check(ScalaClasses(List(badWidget, service, infra, web))))
    assert(err.getMessage.contains("arch4s.lang.Widget"), err.getMessage)

    val sel: ClassSelector = theClass[Widget]
    assert(sel.matchesClass(widget) && !sel.matchesClass(service))
  }

  test("pkg\"...\" values are plain validated patterns") {
    val p: arch4s.core.Package = pkg"com.myapp..web"
    assertEquals(p.value, "com.myapp..web")
    assert(PackagePattern.matches(p, "com.myapp.app.web"))
    assertEquals(typeName"com.myapp.Foo".value, "com.myapp.Foo")
    assertEquals(methodName"com.myapp.Foo.bar".value, "com.myapp.Foo.bar")
  }
end DslMacrosTest
