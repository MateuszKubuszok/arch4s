package arch4s.importer.fixtures.shapes

import arch4s.importer.fixtures.opaque.Ids

trait Phantom[A] // phantom: A is never used
class Tagged[A](val value: Int) // phantom A

enum Color:
  case Red, Green

trait Shape

object Shapes:
  extension (s: String) def shout: String = s.toUpperCase
  extension (n: Int) def twice: Int = n * 2

type UserIdAlias = Ids.UserId
type IntFn = Int => String
type Pair = (Int, String)
type ListLambda = [X] =>> List[X]

class ShapesUser:
  import Shapes.{shout, twice}

  def arr: Array[String] = Array("a")
  def prims: (Int, Boolean, Double) = (1, true, 2.0)
  def tagged: Tagged[Ids.UserId] = Tagged(1)
  def phantom: Phantom[Ids.UserId] = new Phantom[Ids.UserId] {}
  def union(x: String | Int): String = x.toString
  def inter(x: Shape & Serializable): String = x.toString
  def fn(f: IntFn): String = f(1)
  def pair: Pair = (1, "a")
  val lit: String = "lit"
  def singleton(s: lit.type): String = s
  def lam[F[_]](f: F[Int]): F[Int] = f
  def ext(s: String): String = s.shout
  def ext2(n: Int): Int = n.twice
  def color: Color = Color.Red
