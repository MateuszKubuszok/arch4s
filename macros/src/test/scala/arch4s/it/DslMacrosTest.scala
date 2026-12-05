package arch4s.it

import arch4s.core.*
import arch4s.lang.Widget // named import only - a wildcard arch4s.lang.* would clash with arch4s.macros.* on `theClass`
import arch4s.macros.* // single wildcard import: re-exports the whole arch4s.lang DSL plus the interpolators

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

  test("`classes in theClass[Foo]` and `classes in theClass\"...\"` selectors") {
    val selT: ClassSelector = classes in theClass[Widget]
    assert(selT.matchesClass(widget) && !selT.matchesClass(service))
    val selL: ClassSelector = classes in theClass"arch4s.lang.Widget"
    assert(selL.matchesClass(widget) && !selL.matchesClass(service))
    assertEquals(selL.description, selT.description) // selectors are function-based, compare descriptions
  }

  test("theClass\"...\" works as a rule root") {
    val rule = theClass"com.myapp.web.WebController".should:
      not(access(classes in pkg"com.myapp..infra"))
    rule.check(model)
    val badWeb =
      web.copy(dependencies = List(Dependency(web.ref, None, ClassRef("com.myapp.infra.UserRepository"), DepKind.Call)))
    val err = intercept[Arch4sAssertionError](rule.check(ScalaClasses(List(widget, service, infra, badWeb))))
    assert(err.getMessage.contains("com.myapp.infra.UserRepository"), err.getMessage)
  }

  test("theClass[Foo].member is a validated MethodName usable in a method(...) rule") {
    val m: arch4s.core.MethodName = theClass[Widget].someMethod
    assertEquals(m.value, "arch4s.lang.Widget.someMethod")
    val m2: arch4s.core.MethodName = theClass"arch4s.lang.Widget".otherMethod
    assertEquals(m2.value, "arch4s.lang.Widget.otherMethod")

    // member-restricted origin: only dependencies originating from `someMethod` count
    val withMember = widget.copy(dependencies = List(
      Dependency(widget.ref, Some("someMethod"), ClassRef("com.myapp.service.UserService"), DepKind.Call),
      Dependency(widget.ref, Some("otherMethod"), ClassRef("com.myapp.infra.UserRepository"), DepKind.Call)
    ))
    val restricted = classes.should:
      in(theClass"arch4s.lang.Widget"):
        method(theClass[Widget].someMethod):
          not(access(classes in pkg"com.myapp..service"))
    val err = intercept[Arch4sAssertionError](restricted.check(ScalaClasses(List(withMember, service, infra, web))))
    assert(err.getMessage.contains("com.myapp.service.UserService"), err.getMessage)
    // the infra dependency comes from another member, so this rule passes
    val ok = classes.should:
      in(theClass"arch4s.lang.Widget"):
        method(theClass[Widget].someMethod):
          not(access(classes in pkg"com.myapp..infra"))
    ok.check(ScalaClasses(List(withMember, service, infra, web)))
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
    assertEquals(method"com.myapp.Foo.bar".value, "com.myapp.Foo.bar")
  }
end DslMacrosTest
