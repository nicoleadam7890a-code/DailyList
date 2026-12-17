fun greet(name: String): String = "Hello, $name!"

fun main() {
    val numbers = listOf(1, 2, 3, 4, 5)
    println(greet("Kotlin"))
    println("Even numbers: ${numbers.filter { it % 2 == 0 }}")
}