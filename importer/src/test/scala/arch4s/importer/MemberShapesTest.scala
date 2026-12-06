package arch4s.importer

import arch4s.core.*
import arch4s.lang.*
import arch4s.importer.fixtures.members.*

/** Verifies that methods/extension methods with parameters, multiple parameter lists, `using` (given) clauses, varargs,
  * default arguments, type parameters and `inline` defs are imported as members - and that dependencies in their bodies
  * (including inline bodies) are attributed to the right member.
  */
class MemberShapesTest extends munit.FunSuite:
  // build.sbt passes -Darch4s.testClasses=<Test/classDirectory> and forks the test JVM
  val imported: ScalaTypes = TastyImporter.importSystemProperty("arch4s.testClasses")

  private def memberOf(t: ScalaType, name: String): Member =
    t.members
      .find(_.name == name)
      .getOrElse(fail(s"member $name missing in ${t.ref.fullName}: ${t.members.map(_.name)}"))

  private val shapes = imported.byFullName(TypeName("arch4s.importer.fixtures.members.MemberShapes")).get
  private val exts = imported.byFullName(TypeName("arch4s.importer.fixtures.members.Exts")).get
  private val withValParams = imported.byFullName(TypeName("arch4s.importer.fixtures.members.WithValParams")).get

  test("plain, curried, varargs and default-arg methods record all parameter lists") {
    val plain = memberOf(shapes, "plain")
    assertEquals(plain.kind, MemberKind.Method)
    assertEquals(plain.parameterTypes, List("scala.Int", "scala.Predef.String"))
    assertEquals(memberOf(shapes, "curried").parameterTypes, List("scala.Int", "scala.Predef.String"))
    assert(memberOf(shapes, "varargs").parameterTypes.head.startsWith("scala.collection.immutable.Seq[scala.Int]"))
    assertEquals(memberOf(shapes, "default").parameterTypes, List("scala.Int"))
  }

  test("using (given) clauses are captured as parameters and their types as dependencies of the method") {
    val usingParam = memberOf(shapes, "usingParam")
    assertEquals(usingParam.parameterTypes, List("scala.Int", "scala.math.Ordering[scala.Int]"))
    assert(usingParam.signature.contains("ord: scala.math.Ordering[scala.Int]"))
    val orderingDeps = shapes.dependencies.filter(_.target.fullName == "scala.math.Ordering")
    assert(orderingDeps.nonEmpty)
    // parameter type references belong to the enclosing method, not to the parameter itself
    assert(orderingDeps.exists(_.originMember.contains("usingParam")), orderingDeps.map(_.originMember).toString)
    assert(!orderingDeps.exists(_.originMember.contains("ord")), orderingDeps.map(_.originMember).toString)
  }

  test("type parameters appear in the signature") {
    val generic = memberOf(shapes, "generic")
    assert(generic.signature.startsWith("generic[A]("), generic.signature)
    assertEquals(generic.parameterTypes, List("A", "scala.collection.immutable.List[A]"))
  }

  test("inline defs carry the Inline flag and their body dependencies are attributed to them") {
    val inlined = memberOf(shapes, "inlined")
    assert(inlined.flags(MemberFlag.Inline), inlined.flags.toString)
    val depCalls = shapes.dependencies.filter(d =>
      d.target.fullName == "arch4s.importer.fixtures.members.Dep" && d.kind == DepKind.Call
    )
    assert(depCalls.exists(_.originMember.contains("inlined")), depCalls.map(_.originMember).toString)
    assert(depCalls.exists(_.originMember.contains("plain")), depCalls.map(_.originMember).toString)
  }

  test("givens are Val members with the Given flag") {
    val givenInt = memberOf(shapes, "givenInt")
    assertEquals(givenInt.kind, MemberKind.Val)
    assert(givenInt.flags(MemberFlag.Given))
    assertEquals(memberOf(shapes, "givenOrdering").returnType, Some("scala.math.Ordering[scala.Int]"))
  }

  test("constructor value parameters (incl. val params) are captured") {
    val ctor = memberOf(shapes, "<init>")
    assertEquals(ctor.kind, MemberKind.Constructor)
    assertEquals(ctor.parameterTypes, List("arch4s.importer.fixtures.members.Dep"))
    val ctor2 = memberOf(withValParams, "<init>")
    assertEquals(ctor2.parameterTypes, List("scala.Int", "scala.Predef.String"))
    assertEquals(memberOf(withValParams, "a").kind, MemberKind.Val)
    assertEquals(memberOf(withValParams, "b").kind, MemberKind.Val)
  }

  test("extension methods: receiver + params + using are captured, kind/flags are Extension (and Inline)") {
    val repeated = memberOf(exts, "repeated")
    assertEquals(repeated.kind, MemberKind.Extension)
    assert(repeated.flags(MemberFlag.Extension))
    assertEquals(repeated.parameterTypes, List("scala.Predef.String", "scala.Int"))
    val shouting = memberOf(exts, "shouting")
    assertEquals(shouting.parameterTypes, List("scala.Predef.String", "arch4s.importer.fixtures.members.Dummy"))
    assert(
      exts.dependencies
        .filter(_.target.fullName == "arch4s.importer.fixtures.members.Dummy")
        .forall(_.originMember.contains("shouting"))
    )
    val inlinedExt = memberOf(exts, "inlinedExt")
    assertEquals(inlinedExt.kind, MemberKind.Extension)
    assert(inlinedExt.flags(MemberFlag.Extension) && inlinedExt.flags(MemberFlag.Inline))
  }

  test("theType[Foo].member works for inline and extension methods (name-based)") {
    assertEquals(theType[MemberShapes].inlined.value, "arch4s.importer.fixtures.members.MemberShapes.inlined")
    assertEquals(theType[Exts.type].inlinedExt.value, "arch4s.importer.fixtures.members.Exts.inlinedExt")
  }
end MemberShapesTest
