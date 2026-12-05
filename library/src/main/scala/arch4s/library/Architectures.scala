package arch4s.library

import arch4s.core.Package
import arch4s.lang.{ArchRule, ClassSelector, Directive, Rules, SegmentSpec}

/** Ready-made architecture styles, the equivalent of ArchUnit's `Architectures`. */
object Architectures:

  final case class Layer(name: String, packagePattern: Package):
    def selector: ClassSelector =
      ClassSelector.all.in(packagePattern)

    def directive: Directive = Directive(selector)

  /** Classic layered architecture: each layer may only depend on the layers below it (and on classes in its own
    * package). Classes outside all layers are not checked.
    *
    * {{{
    * val rule = layeredArchitecture(
    *   Layer("web", Package("com.myapp..web")),
    *   Layer("service", "com.myapp..service"),
    *   Layer("infra", "com.myapp..infra"))
    * }}}
    */
  def layeredArchitecture(layers: Layer*): ArchRule =
    val ls = layers.toList
    val specs = ls.zipWithIndex.map { case (layer, i) =>
      val allowed = ls.drop(i + 1).map(_.directive)
      SegmentSpec(Some(layer.packagePattern), permissions = allowed, mayOnly = true)
    }
    Rules.segments(s"layered architecture: ${ls.map(_.name).mkString(" -> ")}", specs)

  /** Simplified onion architecture: `domain` at the center, then `application`, then `adapters`.
    *   - domain may only depend on itself, and may only be accessed by application and adapters
    *   - application may only depend on domain, and only be accessed by adapters
    *   - adapters may depend on domain and application
    */
  def onionArchitecture(domain: Package, application: Package, adapters: Package): ArchRule =
    val d = ClassSelector.all.in(domain)
    val a = ClassSelector.all.in(application)
    val ad = ClassSelector.all.in(adapters)
    Rules.segments(
      s"onion architecture: ${domain.value} -> ${application.value} -> ${adapters.value}",
      List(
        SegmentSpec(Some(domain), mayOnly = true, onlyBeAccessedBy = List(a, ad), checkReverse = true),
        SegmentSpec(
          Some(application),
          permissions = List(Directive(d)),
          mayOnly = true,
          onlyBeAccessedBy = List(ad),
          checkReverse = true
        ),
        SegmentSpec(Some(adapters), permissions = List(Directive(d), Directive(a)), mayOnly = true)
      )
    )

  /** Simplified hexagonal architecture: `domain` implements `ports`, `adapters` use them, and nothing may depend on the
    * adapters.
    *   - domain may only depend on ports
    *   - ports may only be accessed by domain and adapters
    *   - adapters may depend on domain and ports, and must not be accessed by anyone
    */
  def hexagonalArchitecture(domain: Package, ports: Package, adapters: Package): ArchRule =
    val d = ClassSelector.all.in(domain)
    val p = ClassSelector.all.in(ports)
    val ad = ClassSelector.all.in(adapters)
    Rules.segments(
      s"hexagonal architecture: ports <- ${domain.value}, ports <- ${adapters.value}",
      List(
        SegmentSpec(Some(domain), permissions = List(Directive(p)), mayOnly = true),
        SegmentSpec(Some(ports), mayOnly = true, onlyBeAccessedBy = List(d, ad), checkReverse = true),
        SegmentSpec(Some(adapters), permissions = List(Directive(d), Directive(p)), mayOnly = true, checkReverse = true)
      )
    )
end Architectures
