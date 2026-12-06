package arch4s.library

import arch4s.core.{Package, TypeName}
import arch4s.lang.*

/** General coding rules, the equivalent of ArchUnit's `GeneralCodingRules`. Each rule is expressed with the standard
  * DSL: a top-level prohibition.
  */
object GeneralCodingRules:

  /** No class may depend on `java.util.logging` (use a proper logging facade / scala-logging). */
  val noJavaUtilLogging: ArchRule =
    types.should:
      not(access(types in Package("java.util.logging..")))

  /** No class may depend on Joda-Time (use java.time). */
  val noJodaTime: ArchRule =
    types.should:
      not(access(types in Package("org.joda.time..")))

  /** No class may reference the generic exception types directly in signatures/throws (throw/catch specific exception
    * types instead). Approximation: any dependency edge to those types.
    */
  val noGenericExceptions: ArchRule =
    types.should:
      not(
        access(
          types that (
            c =>
              Set("java.lang.Exception", "java.lang.RuntimeException", "java.lang.Throwable", "java.lang.Error")
                .contains(c.name),
            "is a generic exception type"
          )
        )
      )
end GeneralCodingRules
