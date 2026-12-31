package com.kabifff.astravoice.features

/** Standard amateur-radio phonetic spelling, computed entirely offline. */
object PhoneticAlphabet {
 private val words = listOf("Alfa", "Bravo", "Charlie", "Delta", "Echo", "Foxtrot", "Golf", "Hotel", "India", "Juliett", "Kilo", "Lima", "Mike", "November", "Oscar", "Papa", "Quebec", "Romeo", "Sierra", "Tango", "Uniform", "Victor", "Whiskey", "X-ray", "Yankee", "Zulu")
 private val digits = listOf("Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine")
 fun spell(input: String): String {
  require(input.length <= 80) { "Input too long" }
  return input.uppercase().mapNotNull { char ->
   when (char) {
    in 'A'..'Z' -> words[char - 'A']
    in '0'..'9' -> digits[char - '0']
    ' ' -> "/"
    else -> null
   }
  }.joinToString(" ")
 }
 fun quiz(index: Int): Pair<Char, String> {
  val position = Math.floorMod(index, 26)
  return ('A' + position) to words[position]
 }
}
