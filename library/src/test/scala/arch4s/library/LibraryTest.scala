package arch4s.library

import arch4s.core.*
import arch4s.lang.Arch4sAssertionError

class LibraryTest extends munit.FunSuite:
  private def cls(pkg: String, name: String, deps: (String, DepKind)*): ScalaClass =
    val ref = ClassRef(s"$pkg.$name")
    ScalaClass(ref, pkg, Set.empty, Nil, Nil, Nil, deps.map((t, k) => Dependency(ref, None, ClassRef(t), k)).toList)

  test("noPackageCycles passes on an acyclic package graph") {
    val model = ScalaClasses(
      List(
        cls("com.app.web", "Web", ("com.app.service.Svc", DepKind.Call)),
        cls("com.app.service", "Svc", ("com.app.infra.Repo", DepKind.Call)),
        cls("com.app.infra", "Repo")
      )
    )
    Slices.noPackageCycles().check(model)
  }

  test("noPackageCycles reports a concrete cycle") {
    val model = ScalaClasses(
      List(
        cls("com.app.a", "A", ("com.app.b.B", DepKind.Call)),
        cls("com.app.b", "B", ("com.app.c.C", DepKind.Call)),
        cls("com.app.c", "C", ("com.app.a.A", DepKind.TypeReference))
      )
    )
    val err = intercept[Arch4sAssertionError](Slices.noPackageCycles().check(model))
    assert(
      err.getMessage.contains("com.app.a") && err.getMessage.contains("com.app.b") && err.getMessage.contains(
        "com.app.c"
      )
    )
    assert(err.getMessage.contains("->"))
  }

  test("noPackageCycles detects a self-dependency between two classes of one package") {
    val model = ScalaClasses(
      List(cls("com.app.a", "A", ("com.app.b.B", DepKind.Call)), cls("com.app.b", "B", ("com.app.a.A", DepKind.Call)))
    )
    val result = Slices.noPackageCycles().evaluate(model)
    assert(result.hasViolation)
  }

  test("layeredArchitecture passes when layers only depend downwards") {
    import Architectures.*
    val model = ScalaClasses(
      List(
        cls("com.app.web", "Web", ("com.app.service.Svc", DepKind.Call)),
        cls("com.app.service", "Svc", ("com.app.infra.Repo", DepKind.Call)),
        cls("com.app.infra", "Repo")
      )
    )
    layeredArchitecture(
      Layer("web", Package("com.app..web")),
      Layer("service", Package("com.app..service")),
      Layer("infra", Package("com.app..infra"))
    ).check(model)
  }

  test("layeredArchitecture fails when a lower layer depends on a higher one") {
    import Architectures.*
    val model =
      ScalaClasses(List(cls("com.app.web", "Web"), cls("com.app.infra", "Repo", ("com.app.web.Web", DepKind.Call))))
    val rule = layeredArchitecture(Layer("web", Package("com.app..web")), Layer("infra", Package("com.app..infra")))
    val err = intercept[Arch4sAssertionError](rule.check(model))
    assert(err.getMessage.contains("com.app.infra.Repo"))
    assert(err.getMessage.contains("may only access"))
  }
end LibraryTest
