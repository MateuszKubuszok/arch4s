package arch4s.library

import arch4s.core.ScalaClasses
import arch4s.lang.{ArchRule, EvaluationResult, Violation}

/** A store of known (frozen) violations, the equivalent of ArchUnit's `ViolationStore`. */
trait ViolationStore:
  def load(): Set[String]
  def save(keys: Set[String]): Unit

/** Freezing rules, the equivalent of ArchUnit's `FreezingArchRule`: violations already present in the store are
  * tolerated; only new violations fail the check.
  */
object Freeze:

  /** Wraps `rule` so that violations whose key is already in `store` do not fail the check. */
  def freeze(rule: ArchRule, store: ViolationStore): ArchRule =
    ArchRule(
      s"(frozen) ${rule.description}",
      classes =>
        val result = rule.evaluate(classes)
        val frozen = store.load()
        result.copy(violations = result.violations.filterNot(v => frozen(v.key)))
      ,
      priority = rule.priority,
      allowEmpty = rule.allowEmpty
    )

  /** Re-generates the store: evaluates `rule` and writes all current violation keys to `store`. */
  def writeStore(rule: ArchRule, classes: ScalaClasses, store: ViolationStore): Unit =
    store.save(rule.evaluate(classes).violations.map(_.key).toSet)
end Freeze
