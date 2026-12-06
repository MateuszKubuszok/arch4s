package arch4s.lang

import arch4s.core.*

/** Exercises the compile-time validated interpolators (`pkg"..."`, `theType"..."`, `typeName"..."`, `method"..."`) in
  * the DSL - they are part of `arch4s.lang` and expand on every platform.
  */
class DslMacrosTest extends munit.FunSuite:
  private def cls(pkg: String, name: String, deps: String*): ScalaType =
    val ref = TypeRef(s"$pkg.$name")
    ScalaType(
      ref,
      pkg,
      Set.empty,
      Nil,
      Nil,
      Nil,
      deps.map(t => Dependency(ref, None, TypeRef(t), DepKind.Call)).toList
    )

  private val widget = cls("arch4s.lang", "Widget")
  private val service = cls("com.myapp.service", "UserService", "arch4s.lang.Widget")
  private val infra = cls("com.myapp.infra", "UserRepository")
  private val web = cls("com.myapp.web", "WebController", "com.myapp.service.UserService")
  private val model = ScalaTypes(List(widget, service, infra, web))

  test("`types in pkg\"...\"` selector") {
    val sel: TypeSelector = types in pkg"com.myapp..service"
    assert(sel.matchesType(service))
    assert(!sel.matchesType(web))
    assert((types in pkg"com.myapp..web").matchesType(web))
  }

  test("`in pkg\"...\"` segment verb") {
    val rule = types.should:
      in(pkg"com.myapp..web"):
        not(access(types in pkg"com.myapp..infra"))
    rule.check(model)
    val badWeb =
      web.copy(dependencies = List(Dependency(web.ref, None, TypeRef("com.myapp.infra.UserRepository"), DepKind.Call)))
    val err = intercept[Arch4sAssertionError](rule.check(ScalaTypes(List(widget, service, infra, badWeb))))
    assert(err.getMessage.contains("com.myapp.infra.UserRepository"), err.getMessage)
  }

  test("`types in typeName\"...\"` and `in typeName\"...\"` segment") {
    val sel = types in typeName"com.myapp.web.WebController"
    assert(sel.matchesType(web))
    assert(!sel.matchesType(service))
    val rule = types.should:
      in(typeName"com.myapp.web.WebController"):
        not(access(types in pkg"com.myapp..infra"))
    rule.check(model)
  }

  test("`types in theType[Foo]` and `types in theType\"...\"` selectors") {
    val selT: TypeSelector = types in theType[Widget]
    assert(selT.matchesType(widget) && !selT.matchesType(service))
    val selL: TypeSelector = types in theType"arch4s.lang.Widget"
    assert(selL.matchesType(widget) && !selL.matchesType(service))
    assertEquals(selL.description, selT.description) // selectors are function-based, compare descriptions
  }

  test("theType\"...\" works as a rule root") {
    val rule = theType"com.myapp.web.WebController".should:
      not(access(types in pkg"com.myapp..infra"))
    rule.check(model)
    val badWeb =
      web.copy(dependencies = List(Dependency(web.ref, None, TypeRef("com.myapp.infra.UserRepository"), DepKind.Call)))
    val err = intercept[Arch4sAssertionError](rule.check(ScalaTypes(List(widget, service, infra, badWeb))))
    assert(err.getMessage.contains("com.myapp.infra.UserRepository"), err.getMessage)
  }

  test("theType[Foo].member is a validated MethodName usable in a method(...) rule") {
    val m: arch4s.core.MethodName = theType[Widget].someMethod
    assertEquals(m.value, "arch4s.lang.Widget.someMethod")
    val m2: arch4s.core.MethodName = theType"arch4s.lang.Widget".otherMethod
    assertEquals(m2.value, "arch4s.lang.Widget.otherMethod")

    // member-restricted origin: only dependencies originating from `someMethod` count
    val withMember = widget.copy(dependencies =
      List(
        Dependency(widget.ref, Some("someMethod"), TypeRef("com.myapp.service.UserService"), DepKind.Call),
        Dependency(widget.ref, Some("otherMethod"), TypeRef("com.myapp.infra.UserRepository"), DepKind.Call)
      )
    )
    val restricted = types.should:
      in(theType"arch4s.lang.Widget"):
        method(theType[Widget].someMethod):
          not(access(types in pkg"com.myapp..service"))
    val err = intercept[Arch4sAssertionError](restricted.check(ScalaTypes(List(withMember, service, infra, web))))
    assert(err.getMessage.contains("com.myapp.service.UserService"), err.getMessage)
    // the infra dependency comes from another member, so this rule passes
    val ok = types.should:
      in(theType"arch4s.lang.Widget"):
        method(theType[Widget].someMethod):
          not(access(types in pkg"com.myapp..infra"))
    ok.check(ScalaTypes(List(withMember, service, infra, web)))
  }

  test("theType[T] root and selector with ClassTag inside interpolator-based rules") {
    val rule = theType[Widget].should:
      not(access(types in pkg"com.myapp.."))
    rule.check(model)
    val badWidget = widget.copy(dependencies =
      List(Dependency(widget.ref, None, TypeRef("com.myapp.service.UserService"), DepKind.Call))
    )
    val err = intercept[Arch4sAssertionError](rule.check(ScalaTypes(List(badWidget, service, infra, web))))
    assert(err.getMessage.contains("arch4s.lang.Widget"), err.getMessage)

    val sel: TypeSelector = theType[Widget]
    assert(sel.matchesType(widget) && !sel.matchesType(service))
  }

  test("pkg\"...\" values are plain validated patterns") {
    val p: arch4s.core.Package = pkg"com.myapp..web"
    assertEquals(p.value, "com.myapp..web")
    assert(PackagePattern.matches(p, "com.myapp.app.web"))
    assertEquals(typeName"com.myapp.Foo".value, "com.myapp.Foo")
    assertEquals(method"com.myapp.Foo.bar".value, "com.myapp.Foo.bar")
  }
end DslMacrosTest
