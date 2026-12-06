package com.example.app.domain

trait Repository[A]:
  def find(id: A): Option[String]

sealed trait UserEvent
case class UserCreated(id: Ids.UserId) extends UserEvent
