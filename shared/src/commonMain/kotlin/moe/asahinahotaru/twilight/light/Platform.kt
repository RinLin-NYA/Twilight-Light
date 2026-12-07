package moe.asahinahotaru.twilight.light

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
