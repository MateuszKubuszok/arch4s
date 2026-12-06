package arch4s.lang

import arch4s.core.*

/** A hand-built model so DSL semantics can be tested without the tasty importer. */
object TestModel:
  def cls(pkg: String, name: String, deps: Dependency*): ScalaType =
    val ref = TypeRef(s"$pkg.$name")
    ScalaType(ref, pkg, Set.empty, Nil, Nil, Nil, deps.toList)

  def dep(origin: ScalaType, target: String, kind: DepKind = DepKind.Call): Dependency =
    Dependency(origin.ref, Some("run"), TypeRef(target), kind)

  val web: ScalaType = cls("com.myapp.web", "WebController")
  val service: ScalaType = cls("com.myapp.service", "UserService")
  val infra: ScalaType = cls("com.myapp.infra.db", "UserRepository")

  def model: ScalaTypes =
    val webWithDeps = web.copy(dependencies = List(dep(web, "com.myapp.service.UserService")))
    val serviceWithDeps = service.copy(dependencies = List(dep(service, "com.myapp.infra.db.UserRepository")))
    val infraWithDeps = infra.copy(dependencies = List(dep(infra, "com.myapp.service.UserService")))
    ScalaTypes(List(webWithDeps, serviceWithDeps, infraWithDeps))
end TestModel

class DslTest extends munit.FunSuite:
  import TestModel.*

  test("prohibition rule passes when nothing forbidden is accessed (braceless)") {
    val rule = types.should:
      in(Package("com.myapp..web")):
        not(access(types in Package("com.myapp..infra")))
    rule.check(model)
  }

  test("prohibition rule fails when a forbidden dependency exists (braceless)") {
    val badModel = ScalaTypes(List(web.copy(dependencies = List(dep(web, "com.myapp.infra.db.UserRepository")))))
    val rule = types.should:
      in(Package("com.myapp..web")):
        not(access(types in Package("com.myapp..infra")))
    val err = intercept[Arch4sAssertionError](rule.check(badModel))
    assert(err.getMessage.contains("com.myapp.web.WebController"))
    assert(err.getMessage.contains("com.myapp.infra.db.UserRepository"))
    assert(err.getMessage.contains("forbidden"))
  }

  test("may-only rule: allowed access passes, other access fails") {
    val rule = types.should:
      in(Package("com.myapp..web")):
        access(types in Package("com.myapp..service"))
    // web -> service is allowed
    rule.check(model)
    // web -> infra is not in the permission list
    val badModel =
      ScalaTypes(List(web.copy(dependencies = List(dep(web, "com.myapp.infra.db.UserRepository"))), infra))
    val err = intercept[Arch4sAssertionError](rule.check(badModel))
    assert(err.getMessage.contains("may only access"))
  }

  test("intra-package dependencies are always allowed in may-only segments") {
    val other = cls("com.myapp.web", "WebHelper")
    val webWithIntra = web.copy(dependencies = List(dep(web, "com.myapp.web.WebHelper")))
    val rule = types.should:
      in(Package("com.myapp..web")):
        access(types in Package("com.myapp..service"))
    rule.check(ScalaTypes(List(webWithIntra, other, service, infra)))
  }

  test("braces syntax with semicolons works like braceless") {
    val rule = types.should {
      in(Package("com.myapp..web")) {
        not(access(types in Package("com.myapp..infra"))); access(types in Package("com.myapp..service"))
      }
    }
    rule.check(model)
    val badModel = ScalaTypes(List(web.copy(dependencies = List(dep(web, "com.myapp.infra.db.UserRepository")))))
    intercept[Arch4sAssertionError](rule.check(badModel))
  }

  test("top-level prohibition without a segment applies to all types") {
    val rule = types.should:
      not(access(types in Package("com.myapp..infra")))
    // service -> infra exists in the model, so this must fail
    val err = intercept[Arch4sAssertionError](rule.check(model))
    assert(err.getMessage.contains("com.myapp.service.UserService"))
  }

  test("multiple segments are all evaluated") {
    val rule = types.should:
      in(Package("com.myapp..web")):
        not(access(types in Package("com.myapp..infra")))
      in(Package("com.myapp..infra")):
        not(access(types in Package("com.myapp..service")))
    // infra -> service violates the second segment
    val err = intercept[Arch4sAssertionError](rule.check(model))
    assert(err.getMessage.contains("com.myapp.infra.db.UserRepository"))
  }

  test("dependencies to types outside the imported model are ignored") {
    val withExternal =
      web.copy(dependencies = List(dep(web, "java.util.ArrayList"), dep(web, "scala.collection.immutable.List")))
    val rule = types.should:
      in(Package("com.myapp..web")):
        access(types in Package("com.myapp..service"))
    rule.check(ScalaTypes(List(withExternal, service, infra)))
  }

  test("rule description lists segments and directives") {
    val rule = types.should:
      in(Package("com.myapp..web")):
        not(access(types in Package("com.myapp..infra")))
        access(types in Package("com.myapp..service"))
    assert(rule.description.contains("types in package 'com.myapp..web'"))
    assert(rule.description.contains("not access types in package 'com.myapp..infra'"))
    assert(rule.description.contains("access types in package 'com.myapp..service'"))
  }

  test("and/or composition") {
    val r1 = types.should:
      in(Package("com.myapp..web")):
        not(access(types in Package("com.myapp..infra")))
    val r2 = types.should:
      in(Package("com.myapp..infra")):
        not(access(types in Package("com.myapp..web")))
    r1.and(r2).check(model)
    assert(r1.evaluate(model).hasViolation == false)
    val bad = ScalaTypes(List(web.copy(dependencies = List(dep(web, "com.myapp.infra.db.UserRepository")))))
    assert(r1.and(r2).evaluate(bad).hasViolation)
  }
end DslTest
