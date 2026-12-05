package arch4s.library

import arch4s.core.{PackagePattern, ScalaClasses}
import arch4s.lang.{ArchRule, EvaluationResult, Violation}

import scala.collection.mutable

/** Slice-based rules, the equivalent of ArchUnit's `SlicesRuleDefinition`. */
object Slices:

  /** No cyclic dependencies between packages matching `pattern` (default: all packages). Violations report one concrete
    * cycle per cyclic group, e.g. `a -> b -> c -> a`.
    */
  def noPackageCycles(pattern: String = ".."): ArchRule =
    val description = s"packages matching '$pattern' should not form dependency cycles"
    ArchRule(
      description,
      model =>
        val pkgs = model.packages.filter(p => PackagePattern.matches(pattern, p))
        val edges = model.classes
          .filter(c => pkgs.contains(c.packageName))
          .flatMap(c => c.dependencies.map(d => (c.packageName, d.target.packageName)))
          .filter { case (a, b) => a != b && pkgs.contains(b) }
          .distinct
        val graph: Map[String, Set[String]] =
          edges.groupBy(_._1).map((k, v) => k -> v.map(_._2).toSet)
        val cycles = CycleFinder.findCycles(graph)
        EvaluationResult(description, cycles.map(c => Violation(s"package dependency cycle: ${c.mkString(" -> ")}")))
    )
end Slices

private object CycleFinder:
  def findCycles(graph: Map[String, Set[String]]): List[List[String]] =
    sccs(graph).filter(isCyclic(graph)).map(scc => extractCycle(scc, graph))

  private def isCyclic(graph: Map[String, Set[String]])(scc: Set[String]): Boolean =
    scc.size > 1 || scc.exists(n => graph.getOrElse(n, Set.empty).contains(n))

  /** Iterative-safe recursive Tarjan SCC (package graphs are small). */
  private def sccs(graph: Map[String, Set[String]]): List[Set[String]] =
    var counter = 0
    val index = mutable.Map[String, Int]()
    val low = mutable.Map[String, Int]()
    val onStack = mutable.Set[String]()
    val stack = mutable.Stack[String]()
    val result = mutable.ListBuffer[Set[String]]()

    def strongConnect(v: String): Unit =
      index(v) = counter
      low(v) = counter
      counter += 1
      stack.push(v)
      onStack += v
      graph.getOrElse(v, Set.empty).foreach { w =>
        if !index.contains(w) then
          strongConnect(w)
          low(v) = math.min(low(v), low(w))
        else if onStack.contains(w) then low(v) = math.min(low(v), index(w))
      }
      if low(v) == index(v) then
        val scc = mutable.Set[String]()
        var w = stack.pop()
        onStack -= w
        scc += w
        while w != v do
          w = stack.pop()
          onStack -= w
          scc += w
        result += scc.toSet

    graph.keys.foreach(v => if !index.contains(v) then strongConnect(v))
    result.toList

  /** Extracts one concrete cycle inside a strongly connected component. */
  private def extractCycle(scc: Set[String], graph: Map[String, Set[String]]): List[String] =
    val start = scc.head
    val path = mutable.ListBuffer[String](start)
    val onPath = mutable.Set[String](start)
    var cycle: List[String] = Nil

    def dfs(node: String): Unit =
      if cycle.isEmpty then
        graph.getOrElse(node, Set.empty).toList.sorted.filter(scc.contains).foreach { n =>
          if cycle.isEmpty then
            if onPath.contains(n) then cycle = path.drop(path.indexOf(n)).toList :+ n
            else
              path += n
              onPath += n
              dfs(n)
              path.remove(path.length - 1)
              onPath -= n
        }

    dfs(start)
    if cycle.isEmpty then List(start, start) else cycle
end CycleFinder
