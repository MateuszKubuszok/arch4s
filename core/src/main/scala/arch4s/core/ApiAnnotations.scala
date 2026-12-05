package arch4s.core

/** Marks a class or member as part of the public API (the equivalent of ArchUnit's `@PublicApi`).
  * Checked by `arch4s.library.PublicApi` rules: public API must not depend on `@internal` code.
  */
class publicApi extends scala.annotation.Annotation

/** Marks a class or member as internal (the equivalent of ArchUnit's `@Internal`).
  * Checked by `arch4s.library.PublicApi` rules: internal code should only be accessed from allowed packages.
  */
class internal extends scala.annotation.Annotation
