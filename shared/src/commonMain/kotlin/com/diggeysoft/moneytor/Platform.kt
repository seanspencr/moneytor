package com.diggeysoft.moneytor

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
