package app.odysseus.domain.partner

/** The partner chooses and memorises the PIN; very easy ones are refused so nobody can guess it in a few tries. */
object PinPolicy {
    const val LENGTH = 6
    private val common = setOf("112233", "123321", "159753", "124578", "111222", "102030", "010203", "100000", "200000", "121314", "246810", "135790")

    fun isAcceptable(pin: String): Boolean {
        if (pin.length != LENGTH || !pin.all { it in '0'..'9' }) return false
        val d = pin.map { it - '0' }
        if (d.distinct().size == 1) return false
        if ((0 until LENGTH - 1).all { d[it + 1] - d[it] == 1 }) return false
        if ((0 until LENGTH - 1).all { d[it + 1] - d[it] == -1 }) return false
        if (pin.substring(0, 2).repeat(3) == pin || pin.substring(0, 3).repeat(2) == pin) return false
        return pin !in common
    }
}
