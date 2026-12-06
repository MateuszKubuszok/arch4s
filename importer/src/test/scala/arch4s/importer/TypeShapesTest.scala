package arch4s.importer

import arch4s.core.*
import arch4s.lang.*
import arch4s.importer.fixtures.opaque.Ids
import arch4s.importer.fixtures.shapes.*

/** Verifies how non-class type shapes are imported and how `theType[T]` names them - the two must agree. */
class TypeShapesTest extends munit.FunSuite:
  // build.sbt passes -Darch4s.testClasses=<Test/classDirectory> and forks the test JVM
  val imported: ScalaTypes = TastyImporter.importSystemProperty("arch4s.testClasses")
  val user: ScalaType = imported.byFullName(TypeName("arch4s.importer.fixtures.shapes.ShapesUser")).get
  val targets: Set[String] = user.dependencies.map(_.target.fullName).toSet

  test("primitives are model names scala.* and recorded as dependencies") {
    assert(targets("scala.Int") && targets("scala.Boolean") && targets("scala.Double"), targets.mkString(","))
    assertEquals(theType[Int].typeName.value, "scala.Int")
    assertEquals(theType[Boolean].typeName.value, "scala.Boolean")
  }

  test("arrays map to scala.Array in both importer and theType") {
    assert(targets("scala.Array"), targets.mkString(","))
    assertEquals(theType[Array[String]].typeName.value, "scala.Array")
    assertEquals(theType[Array[Int]].typeName.value, "scala.Array")
  }

  test("opaque types keep their own name (not dealiased) in both importer and theType") {
    val opaque = "arch4s.importer.fixtures.opaque.Ids.UserId"
    assert(targets(opaque), targets.mkString(","))
    assertEquals(theType[Ids.UserId].typeName.value, opaque)
    assert(!targets.exists(_.contains("..")), "no double-dot names: " + targets.filter(_.contains("..")))
  }

  test("phantom type parameters erase to the owner; type args are still recorded") {
    assertEquals(theType[Tagged[Ids.UserId]].typeName.value, "arch4s.importer.fixtures.shapes.Tagged")
    assertEquals(theType[Phantom[Ids.UserId]].typeName.value, "arch4s.importer.fixtures.shapes.Phantom")
    assert(targets("arch4s.importer.fixtures.shapes.Tagged"))
    assert(targets("arch4s.importer.fixtures.shapes.Phantom"))
    assert(targets("arch4s.importer.fixtures.opaque.Ids.UserId"))
  }

  test("extension methods are Extension members and their calls are recorded") {
    val shapes = imported.byFullName(TypeName("arch4s.importer.fixtures.shapes.Shapes")).get
    val exts = shapes.members.filter(_.kind == MemberKind.Extension).map(_.name).toSet
    assertEquals(exts, Set("shout", "twice"))
    assert(targets("arch4s.importer.fixtures.shapes.Shapes"), targets.mkString(","))
    // member selection via theType[Foo].member works for extension methods too
    assertEquals(theType[Shapes.type].shout.value, "arch4s.importer.fixtures.shapes.Shapes.shout")
  }

  test("aliases, function types, tuples and type lambdas erase to their class") {
    assertEquals(theType[IntFn].typeName.value, "scala.Function1")
    assertEquals(theType[Int => String].typeName.value, "scala.Function1")
    assertEquals(theType[Pair].typeName.value, "scala.Tuple2")
    assertEquals(theType[(Int, String)].typeName.value, "scala.Tuple2")
    assertEquals(theType[ListLambda[Int]].typeName.value, "scala.collection.immutable.List")
    assert(targets("scala.Function1") && targets("scala.Tuple2"), targets.mkString(","))
  }

  test("enums, objects and singleton types") {
    assertEquals(theType[Color].typeName.value, "arch4s.importer.fixtures.shapes.Color")
    assertEquals(theType[Shapes.type].typeName.value, "arch4s.importer.fixtures.shapes.Shapes")
    val lit = "lit"
    assertEquals(theType[lit.type].typeName.value, "java.lang.String") // singleton widens to its underlying class
    assert(targets("arch4s.importer.fixtures.shapes.Color"))
  }

  test("union and intersection types: model records the components, theType picks lub / left component") {
    assert(targets("java.lang.String") && targets("scala.Int"), targets.mkString(","))
    assert(targets("arch4s.importer.fixtures.shapes.Shape") && targets("java.io.Serializable"))
    assertEquals(theType[String | Int].typeName.value, "scala.Matchable")
    assertEquals(theType[Shape & Serializable].typeName.value, "arch4s.importer.fixtures.shapes.Shape")
  }
end TypeShapesTest
