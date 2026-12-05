package com.example.app

import arch4s.core.*
import arch4s.importer.TastyImporter
import arch4s.library.{Architectures, Slices}
import arch4s.macros.* // single import: re-exports the whole arch4s.lang DSL plus the interpolators
import com.example.app.service.UserService
import com.example.app.web.WebController

/** End-to-end architecture tests: the example app's own `.tasty` files are imported (via
  * `-Darch4s.appClasses=<Compile/classDirectory>` set in build.sbt) and checked.
  */
class ArchitectureTest extends munit.FunSuite:
  val imported: ScalaClasses = TastyImporter.importSystemProperty("arch4s.appClasses")

  test("the example app is imported from tasty") {
    assert(imported.byFullName(typeName"com.example.app.web.WebController").isDefined)
    assert(imported.byFullName(typeName"com.example.app.service.UserService").isDefined)
    assert(imported.byFullName(typeName"com.example.app.infra.db.UserRepository").isDefined)
    val web = imported.byFullName(typeName"com.example.app.web.WebController").get
    assert(
      web.dependencies.exists(_.target.fullName == "com.example.app.service.UserService"),
      s"web deps: ${web.dependencies.map(_.target.fullName)}"
    )
  }

  test("web layer does not access infra directly") {
    val rule = classes.should:
      in(pkg"com.example.app..web"):
        not(access(classes in pkg"com.example.app..infra"))
    rule.check(imported)
  }

  test("layered architecture web -> service -> infra holds") {
    import Architectures.*
    layeredArchitecture(
      Layer("web", pkg"com.example.app..web"),
      Layer("service", pkg"com.example.app..service"),
      Layer("infra", pkg"com.example.app..infra")
    ).check(imported)
  }

  test("no package dependency cycles") {
    Slices.noPackageCycles().check(imported)
  }

  test("violations are reported with class, target and rule details") {
    val rule = classes.should:
      in(pkg"com.example.app..web"):
        not(access(classes in pkg"com.example.app..service"))
    val err = intercept[Arch4sAssertionError](rule.check(imported))
    assert(err.getMessage.contains("com.example.app.web.WebController"), err.getMessage)
    assert(err.getMessage.contains("com.example.app.service.UserService"), err.getMessage)
  }

  test("theClass[T] via ClassTag instead of Java's Foo.class: no web class may access the repository") {
    val rule = classes.should:
      in(pkg"com.example.app..web"):
        not(access(theClass[com.example.app.infra.db.UserRepository]))
    rule.check(imported)
  }

  test("theClass[T] via ClassTag: WebController must not access infra") {
    val rule = theClass[WebController].should:
      not(access(classes in pkg"com.example.app..infra"))
    rule.check(imported)
    // theClass"..." literal spelling of the same rule root (compile-time validated)
    theClass"com.example.app.web.WebController"
      .should:
        not(access(classes in pkg"com.example.app..infra"))
      .check(imported)
    // and a rule about the service via typeName"..." string literal
    val serviceRule = classes.should:
      in(typeName"com.example.app.service.UserService"):
        not(access(classes in pkg"com.example.app..web"))
    serviceRule.check(imported)
  }

  test("theClass[T] as selector combined with `that` predicates") {
    val rule = classes.should:
      in(pkg"com.example.app..web"):
        not(access((theClass[UserService]: ClassSelector).and(classes that (_.isFinal, "are final"))))
    rule.check(imported) // WebController is not final, so the and-selector matches nothing
  }

  test("no class dependency cycles") {
    Slices.noClassCycles().check(imported)
    Slices.noClassCycles(Some(pkg"com.example.app..")).check(imported)
  }

  test("service layer is only accessed by the web layer") {
    val rule = classes.should:
      in(pkg"com.example.app..service"):
        onlyBeAccessedBy(classes in pkg"com.example.app..web")
    rule.check(imported)
    // claiming only infra may access the service fails, because web does
    val wrong = classes.should:
      in(pkg"com.example.app..service"):
        onlyBeAccessedBy(classes in pkg"com.example.app..infra")
    val err = intercept[Arch4sAssertionError](wrong.check(imported))
    assert(err.getMessage.contains("com.example.app.web.WebController"), err.getMessage)
  }

  test("member-level rule: methods of web must not access infra") {
    val rule = classes.should:
      in(pkg"com.example.app..web"):
        methods:
          not(access(classes in pkg"com.example.app..infra"))
    rule.check(imported)
  }

  test("named rules aggregated in a rule set: single pass, per-rule report") {
    val suite = ArchRuleSet(
      "example app rules",
      (classes
        .should:
          in(pkg"com.example.app..web"):
            not(access(classes in pkg"com.example.app..infra"))
        )
        .named("no infra from web"),
      (classes
        .should:
          in(pkg"com.example.app..infra"):
            not(access(classes in pkg"com.example.app..service"))
        )
        .named("no service from infra"),
      Slices.noPackageCycles().named("no package cycles")
    )
    suite.checkAll(imported)
    assertEquals(suite.checkAllEither(imported), Right(()))
    // a violating model reports exactly which named rule failed
    val Left(failures) = suite.checkAllEither(imported.inPackage(pkg"com.example.app..web"))
    assert(failures.ruleNames.nonEmpty)
    assert(failures.ruleNames.contains("no infra from web") || failures.ruleNames.contains("no service from infra"))
  }

  test("public API: @publicApi WebController is captured and not depending on @internal") {
    val web = imported.byFullName(typeName"com.example.app.web.WebController").get
    assert(web.annotations.contains(ClassRef("arch4s.core.publicApi")), s"annotations: ${web.annotations}")
    arch4s.library.PublicApi.noPublicApiDependsOnInternal.check(imported)
  }

  test("rules compose with and/or") {
    val noInfraFromWeb = classes.should:
      in(pkg"com.example.app..web"):
        not(access(classes in pkg"com.example.app..infra"))
    val noServiceFromInfra = classes.should:
      in(pkg"com.example.app..infra"):
        not(access(classes in pkg"com.example.app..service"))
    noInfraFromWeb.and(noServiceFromInfra).and(Slices.noPackageCycles()).check(imported)
  }
end ArchitectureTest
