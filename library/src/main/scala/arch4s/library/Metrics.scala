package arch4s.library

import arch4s.core.ScalaClasses

/** Dependency metrics, a subset of ArchUnit's `library.metrics` (Lakos-style), computed
  * over the class-level dependency graph of the model.
  */
object Metrics:

  final case class LakosMetrics(
      classes: Int,
      dependencies: Int,
      stronglyConnectedComponents: Int,
      /** Number of dependency edges that participate in at least one cycle. */
      cyclicDependencies: Int
  )

  /** Computes Lakos-style metrics: node/edge counts, SCC count (Tarjan) and the number of
    * edges inside cyclic strongly connected components.
    */
  def lakos(model: ScalaClasses): LakosMetrics =
    val names = model.classes.map(_.ref.fullName).toSet
    val edges = model.classes
      .flatMap(c => c.dependencies.map(d => (c.ref.fullName, d.target.fullName)))
      .filter { case (a, b) => a != b && names.contains(b) }
      .distinct
    val graph: Map[String, Set[String]] = edges.groupBy(_._1).map((k, v) => k -> v.map(_._2).toSet)
    val sccs = CycleFinder.findCycles(graph) // only cyclic ones; recompute all SCCs for the count
    val allSccs = countSccs(graph, names)
    val cyclicSccs = sccs.map(_.toSet).toSet
    val cyclicEdges = edges.count { case (a, b) => cyclicSccs.exists(scc => scc(a) && scc(b)) }
    LakosMetrics(model.classes.size, edges.size, allSccs, cyclicEdges)

  private def countSccs(graph: Map[String, Set[String]], nodes: Set[String]): Int =
    // Tarjan SCC count
    var counter = 0
    var count = 0
    val index = scala.collection.mutable.Map[String, Int]()
    val low = scala.collection.mutable.Map[String, Int]()
    val onStack = scala.collection.mutable.Set[String]()
    val stack = scala.collection.mutable.Stack[String]()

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
        else if onStack.contains(w) then
          low(v) = math.min(low(v), index(w))
      }
      if low(v) == index(v) then
        count += 1
        var w = stack.pop()
        onStack -= w
        while w != v do
          w = stack.pop()
          onStack -= w

    nodes.foreach(v => if !index.contains(v) then strongConnect(v))
    count
end Metrics
