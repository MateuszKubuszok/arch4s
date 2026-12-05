package com.example.app

import arch4s.core.*
import arch4s.importer.TastyImporter
import arch4s.lang.*
import arch4s.library.{Architectures, Slices}

/** End-to-end architecture tests: the example app's own `.tasty` files are imported (via
  * `-Darch4s.appClasses=<Compile/classDirectory>` set in build.sbt) and checked.
  */
class ArchitectureTest extends munit.FunSuite:
  val imported: ScalaClasses = TastyImporter.importSystemProperty("arch4s.appClasses")

  test("the example app is imported from tasty") {
    assert(imported.byFullName("com.example.app.web.WebController").isDefined)
    assert(imported.byFullName("com.example.app.service.UserService").isDefined)
    assert(imported.byFullName("com.example.app.infra.db.UserRepository").isDefined)
    val web = imported.byFullName("com.example.app.web.WebController").get
    assert(
      web.dependencies.exists(_.target.fullName == "com.example.app.service.UserService"),
      s"web deps: ${web.dependencies.map(_.target.fullName)}"
    )
  }

  test("web layer does not access infra directly") {
    val rule = classes.should:
      inPackage("com.example.app..web"):
        not(access(classes inPackage "com.example.app..infra"))
    rule.check(imported)
  }

  test("layered architecture web -> service -> infra holds") {
    import Architectures.*
    layeredArchitecture(
      Layer("web", "com.example.app..web"),
      Layer("service", "com.example.app..service"),
      Layer("infra", "com.example.app..infra")
    ).check(imported)
  }

  test("no package dependency cycles") {
    Slices.noPackageCycles().check(imported)
  }

  test("violations are reported with class, target and rule details") {
    val rule = classes.should:
      inPackage("com.example.app..web"):
        not(access(classes inPackage "com.example.app..service"))
    val err = intercept[Arch4sAssertionError](rule.check(imported))
    assert(err.getMessage.contains("com.example.app.web.WebController"), err.getMessage)
    assert(err.getMessage.contains("com.example.app.service.UserService"), err.getMessage)
  }

  test("custom predicates with `that` - web must not use UserRepository specifically") {
    val rule = classes.should:
      inPackage("com.example.app..web"):
        not(access(classes that (_.name == "com.example.app.infra.db.UserRepository", "is UserRepository")))
    rule.check(imported)
  }

  test("no class dependency cycles") {
    Slices.noClassCycles().check(imported)
    Slices.noClassCycles(Some("com.example.app..")).check(imported)
  }

  test("service layer is only accessed by the web layer") {
    val rule = classes.should:
      inPackage("com.example.app..service"):
        onlyBeAccessedBy(classes inPackage "com.example.app..web")
    rule.check(imported)
    // claiming only infra may access the service fails, because web does
    val wrong = classes.should:
      inPackage("com.example.app..service"):
        onlyBeAccessedBy(classes inPackage "com.example.app..infra")
    val err = intercept[Arch4sAssertionError](wrong.check(imported))
    assert(err.getMessage.contains("com.example.app.web.WebController"), err.getMessage)
  }

  test("member-level rule: methods of web must not access infra") {
    val rule = classes.should:
      inPackage("com.example.app..web"):
        methods:
          not(access(classes inPackage "com.example.app..infra"))
    rule.check(imported)
  }

  test("rules compose with and/or") {
    val noInfraFromWeb = classes.should:
      inPackage("com.example.app..web"):
        not(access(classes inPackage "com.example.app..infra"))
    val noServiceFromInfra = classes.should:
      inPackage("com.example.app..infra"):
        not(access(classes inPackage "com.example.app..service"))
    noInfraFromWeb.and(noServiceFromInfra).and(Slices.noPackageCycles()).check(imported)
  }
end ArchitectureTest
