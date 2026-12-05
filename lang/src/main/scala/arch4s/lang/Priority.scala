package arch4s.lang

/** Rule priority, ArchUnit-style: higher priority violations are listed first in reports. */
enum Priority:
  case LOW, MEDIUM, HIGH

  def rank: Int = this match
    case LOW    => 0
    case MEDIUM => 1
    case HIGH   => 2
end Priority
