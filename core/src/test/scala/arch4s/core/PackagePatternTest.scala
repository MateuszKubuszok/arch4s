package arch4s.core

class PackagePatternTest extends munit.FunSuite:
  test("exact package matches itself and subpackages") {
    assert(PackagePattern.matches("com.myapp.web", "com.myapp.web"))
    assert(PackagePattern.matches("com.myapp.web", "com.myapp.web.rest"))
    assert(!PackagePattern.matches("com.myapp.web", "com.myapp.webapp"))
    assert(!PackagePattern.matches("com.myapp.web", "com.myapp.service"))
  }

  test("'..' matches any number of segments including zero") {
    assert(PackagePattern.matches("com.myapp..web", "com.myapp.web"))
    assert(PackagePattern.matches("com.myapp..web", "com.myapp.web.rest"))
    assert(PackagePattern.matches("com.myapp..web", "com.myapp.a.b.web"))
    assert(!PackagePattern.matches("com.myapp..web", "com.myapp.webapp"))
  }

  test("'..' alone matches everything") {
    assert(PackagePattern.matches("..", "com.myapp.web"))
    assert(PackagePattern.matches("..", ""))
  }

  test("leading '..' matches in any package") {
    assert(PackagePattern.matches("..service", "com.myapp.service"))
    assert(PackagePattern.matches("..service", "com.myapp.service.impl"))
    assert(!PackagePattern.matches("..service", "com.myapp.web"))
  }
end PackagePatternTest
