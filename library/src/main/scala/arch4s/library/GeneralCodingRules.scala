package arch4s.library

import arch4s.core.{ClassName, Package}
import arch4s.lang.*

/** General coding rules, the equivalent of ArchUnit's `GeneralCodingRules`. Each rule is expressed with the standard
  * DSL: a top-level prohibition.
  */
object GeneralCodingRules:

  /** No class may depend on `java.util.logging` (use a proper logging facade / scala-logging). */
  val noJavaUtilLogging: ArchRule =
    classes.should:
      not(access(classes in Package("java.util.logging..")))

  /** No class may depend on Joda-Time (use java.time). */
  val noJodaTime: ArchRule =
    classes.should:
      not(access(classes in Package("org.joda.time..")))

  /** No class may reference the generic exception types directly in signatures/throws (throw/catch specific exception
    * types instead). Approximation: any dependency edge to those classes.
    */
  val noGenericExceptions: ArchRule =
    classes.should:
      not(
        access(
          classes that (
            c =>
              Set("java.lang.Exception", "java.lang.RuntimeException", "java.lang.Throwable", "java.lang.Error")
                .contains(c.name),
            "is a generic exception type"
          )
        )
      )
end GeneralCodingRules
