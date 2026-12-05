package arch4s.lang

import arch4s.core.*

/** A hand-built model so DSL semantics can be tested without the tasty importer. */
object TestModel:
  def cls(pkg: String, name: String, deps: Dependency*): ScalaClass =
    val ref = ClassRef(s"$pkg.$name")
    ScalaClass(ref, pkg, Set.empty, Nil, Nil, Nil, deps.toList)

  def dep(origin: ScalaClass, target: String, kind: DepKind = DepKind.Call): Dependency =
    Dependency(origin.ref, Some("run"), ClassRef(target), kind)

  val web: ScalaClass = cls("com.myapp.web", "WebController")
  val service: ScalaClass = cls("com.myapp.service", "UserService")
  val infra: ScalaClass = cls("com.myapp.infra.db", "UserRepository")

  def model: ScalaClasses =
    val webWithDeps = web.copy(dependencies = List(dep(web, "com.myapp.service.UserService")))
    val serviceWithDeps = service.copy(dependencies = List(dep(service, "com.myapp.infra.db.UserRepository")))
    val infraWithDeps = infra.copy(dependencies = List(dep(infra, "com.myapp.service.UserService")))
    ScalaClasses(List(webWithDeps, serviceWithDeps, infraWithDeps))
end TestModel

class DslTest extends munit.FunSuite:
  import TestModel.*

  test("prohibition rule passes when nothing forbidden is accessed (braceless)") {
    val rule = classes.should:
      in(Package("com.myapp..web")):
        not(access(classes in Package("com.myapp..infra")))
    rule.check(model)
  }

  test("prohibition rule fails when a forbidden dependency exists (braceless)") {
    val badModel = ScalaClasses(List(web.copy(dependencies = List(dep(web, "com.myapp.infra.db.UserRepository")))))
    val rule = classes.should:
      in(Package("com.myapp..web")):
        not(access(classes in Package("com.myapp..infra")))
    val err = intercept[Arch4sAssertionError](rule.check(badModel))
    assert(err.getMessage.contains("com.myapp.web.WebController"))
    assert(err.getMessage.contains("com.myapp.infra.db.UserRepository"))
    assert(err.getMessage.contains("forbidden"))
  }

  test("may-only rule: allowed access passes, other access fails") {
    val rule = classes.should:
      in(Package("com.myapp..web")):
        access(classes in Package("com.myapp..service"))
    // web -> service is allowed
    rule.check(model)
    // web -> infra is not in the permission list
    val badModel =
      ScalaClasses(List(web.copy(dependencies = List(dep(web, "com.myapp.infra.db.UserRepository"))), infra))
    val err = intercept[Arch4sAssertionError](rule.check(badModel))
    assert(err.getMessage.contains("may only access"))
  }

  test("intra-package dependencies are always allowed in may-only segments") {
    val other = cls("com.myapp.web", "WebHelper")
    val webWithIntra = web.copy(dependencies = List(dep(web, "com.myapp.web.WebHelper")))
    val rule = classes.should:
      in(Package("com.myapp..web")):
        access(classes in Package("com.myapp..service"))
    rule.check(ScalaClasses(List(webWithIntra, other, service, infra)))
  }

  test("braces syntax with semicolons works like braceless") {
    val rule = classes.should {
      in(Package("com.myapp..web")) {
        not(access(classes in Package("com.myapp..infra"))); access(classes in Package("com.myapp..service"))
      }
    }
    rule.check(model)
    val badModel = ScalaClasses(List(web.copy(dependencies = List(dep(web, "com.myapp.infra.db.UserRepository")))))
    intercept[Arch4sAssertionError](rule.check(badModel))
  }

  test("top-level prohibition without a segment applies to all classes") {
    val rule = classes.should:
      not(access(classes in Package("com.myapp..infra")))
    // service -> infra exists in the model, so this must fail
    val err = intercept[Arch4sAssertionError](rule.check(model))
    assert(err.getMessage.contains("com.myapp.service.UserService"))
  }

  test("multiple segments are all evaluated") {
    val rule = classes.should:
      in(Package("com.myapp..web")):
        not(access(classes in Package("com.myapp..infra")))
      in(Package("com.myapp..infra")):
        not(access(classes in Package("com.myapp..service")))
    // infra -> service violates the second segment
    val err = intercept[Arch4sAssertionError](rule.check(model))
    assert(err.getMessage.contains("com.myapp.infra.db.UserRepository"))
  }

  test("dependencies to classes outside the imported model are ignored") {
    val withExternal =
      web.copy(dependencies = List(dep(web, "java.util.ArrayList"), dep(web, "scala.collection.immutable.List")))
    val rule = classes.should:
      in(Package("com.myapp..web")):
        access(classes in Package("com.myapp..service"))
    rule.check(ScalaClasses(List(withExternal, service, infra)))
  }

  test("rule description lists segments and directives") {
    val rule = classes.should:
      in(Package("com.myapp..web")):
        not(access(classes in Package("com.myapp..infra")))
        access(classes in Package("com.myapp..service"))
    assert(rule.description.contains("classes in package 'com.myapp..web'"))
    assert(rule.description.contains("not access classes in package 'com.myapp..infra'"))
    assert(rule.description.contains("access classes in package 'com.myapp..service'"))
  }

  test("and/or composition") {
    val r1 = classes.should:
      in(Package("com.myapp..web")):
        not(access(classes in Package("com.myapp..infra")))
    val r2 = classes.should:
      in(Package("com.myapp..infra")):
        not(access(classes in Package("com.myapp..web")))
    r1.and(r2).check(model)
    assert(r1.evaluate(model).hasViolation == false)
    val bad = ScalaClasses(List(web.copy(dependencies = List(dep(web, "com.myapp.infra.db.UserRepository")))))
    assert(r1.and(r2).evaluate(bad).hasViolation)
  }
end DslTest
