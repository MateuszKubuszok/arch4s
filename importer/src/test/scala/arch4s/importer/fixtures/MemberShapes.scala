package arch4s.importer.fixtures.members

class Dep:
  def ping: Int = 1

object Exts:
  extension (s: String) def repeated(n: Int): String = s * n
  extension (s: String) def shouting(using dummy: Dummy): String = s.toUpperCase
  extension (s: String) inline def inlinedExt: String = s + s

class Dummy:
  def d: Int = 0

case class WithValParams(val a: Int, val b: String)

class MemberShapes(val dep: Dep):
  def plain(x: Int, s: String): Int = x + s.length + dep.ping
  def curried(x: Int)(y: String): Int = x + y.length
  def usingParam(x: Int)(using ord: Ordering[Int]): Int = ord.compare(x, 0)
  def varargs(xs: Int*): Int = xs.sum
  def default(x: Int = 1): Int = x
  def generic[A](x: A)(ys: List[A]): Int = ys.size
  inline def inlined(x: Int): Int = x + dep.ping
  def helper(): Int = 42
  given givenInt: Int = 42
  given givenOrdering: Ordering[Int] = Ordering.Int
