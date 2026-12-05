package arch4s.importer.fixtures.opaque

object Ids:
  opaque type UserId = String

class UserRepo:
  // used outside `Ids`, so the opaque alias does NOT dealias: the tasty keeps `Ids.UserId`
  def find(id: Ids.UserId): String = id.toString
  def count(ids: List[Ids.UserId]): Int = ids.size
