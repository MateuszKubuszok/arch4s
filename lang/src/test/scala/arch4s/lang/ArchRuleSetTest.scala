package arch4s.lang

import arch4s.core.*

class ArchRuleSetTest extends munit.FunSuite:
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

  private val web = cls("com.myapp.web", "WebController", "com.myapp.service.UserService")
  private val service = cls("com.myapp.service", "UserService")
  private val infra = cls("com.myapp.infra", "UserRepository")
  private val model = ScalaClasses(List(web, service, infra))

  private val noInfraFromWeb = (classes
    .should:
      in(Package("com.myapp..web")):
        not(access(classes in Package("com.myapp..infra")))
    )
    .named("no infra from web")

  private val noServiceFromWeb = (classes
    .should:
      in(Package("com.myapp..web")):
        not(access(classes in Package("com.myapp..service")))
    )
    .named("no service from web")

  test("checkAll passes when all rules hold") {
    ArchRuleSet("app rules", noInfraFromWeb).checkAll(model)
    assertEquals(ArchRuleSet("app rules", noInfraFromWeb).checkAllEither(model), Right(()))
  }

  test("a single pass reports exactly which named rules were violated") {
    val badWeb =
      web.copy(dependencies = List(Dependency(web.ref, None, ClassRef("com.myapp.infra.UserRepository"), DepKind.Call)))
    val bad = ScalaClasses(List(badWeb, service, infra))
    val suite = ArchRuleSet("app rules", noInfraFromWeb, noServiceFromWeb)
    val Left(failures) = suite.checkAllEither(bad)
    assertEquals(failures.ruleNames, List("no infra from web"))
    assert(failures.failures.head.result.violations.exists(_.description.contains("com.myapp.infra.UserRepository")))
    // checkAll throws a report naming the violated rule
    val err = intercept[Arch4sAssertionError](suite.checkAll(bad))
    assert(err.getMessage.contains("app rules"), err.getMessage)
    assert(err.getMessage.contains("no infra from web"), err.getMessage)
    assert(!err.getMessage.contains("no service from web]"), err.getMessage)
  }

  test("rules without a name fall back to their description in reports") {
    val unnamed = classes.should:
      in(Package("com.myapp..web")):
        not(access(classes in Package("com.myapp..service")))
    val bad = ScalaClasses(List(web, service, infra))
    val suite = ArchRuleSet("set", unnamed)
    val err = intercept[Arch4sAssertionError](suite.checkAll(bad))
    assert(err.getMessage.contains("classes in package 'com.myapp..web'"), err.getMessage)
  }

  test("an empty-should rule counts as a failure in the set unless allowed") {
    val empty = (classes
      .should:
        in(Package("com.nonexistent..")):
          not(access(classes in Package("com.myapp..")))
      )
      .named("empty rule")
    val suite = ArchRuleSet("set", empty, noInfraFromWeb)
    val Left(failures) = suite.checkAllEither(model)
    assertEquals(failures.ruleNames, List("empty rule"))
    ArchRuleSet("set", empty.allowEmptyShould, noInfraFromWeb).checkAll(model)
  }

  test("evaluateAll evaluates every rule against the same model (one pass)") {
    val suite = ArchRuleSet("set", noInfraFromWeb, noServiceFromWeb)
    val results = suite.evaluateAll(model)
    assertEquals(results.size, 2)
    assert(results.forall(_._2.considered == 1))
  }
end ArchRuleSetTest
