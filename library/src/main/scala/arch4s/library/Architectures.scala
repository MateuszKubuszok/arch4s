package arch4s.library

import arch4s.lang.{ArchRule, ClassSelector, Rules, SegmentSpec}

/** Ready-made architecture styles, the equivalent of ArchUnit's `Architectures`. */
object Architectures:

  final case class Layer(name: String, packagePattern: String):
    def selector: ClassSelector =
      ClassSelector(_ => true, s"classes in package '$packagePattern'").inPackage(packagePattern)

  /** Classic layered architecture: each layer may only depend on the layers below it
    * (and on classes in its own package). Classes outside all layers are not checked.
    *
    * {{{
    * val rule = layeredArchitecture(
    *   Layer("web", "com.myapp..web"),
    *   Layer("service", "com.myapp..service"),
    *   Layer("infra", "com.myapp..infra"))
    * }}}
    */
  def layeredArchitecture(layers: Layer*): ArchRule =
    val ls = layers.toList
    val specs = ls.zipWithIndex.map { case (layer, i) =>
      val allowed = ls.drop(i + 1).map(_.selector)
      SegmentSpec(Some(layer.packagePattern), allowed, Nil, mayOnly = true)
    }
    Rules.segments(s"layered architecture: ${ls.map(_.name).mkString(" -> ")}", specs)
end Architectures
