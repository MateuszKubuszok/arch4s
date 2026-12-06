package com.example.app.domain

object Ids:
  opaque type UserId = String

  def parse(raw: String): UserId = raw
