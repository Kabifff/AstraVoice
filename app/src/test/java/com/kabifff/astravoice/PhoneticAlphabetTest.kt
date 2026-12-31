package com.kabifff.astravoice

import com.kabifff.astravoice.features.PhoneticAlphabet
import org.junit.Assert.*
import org.junit.Test

class PhoneticAlphabetTest {
 @Test fun spellsCallSign() {
  assertEquals("Kilo Foxtrot Zero Whiskey November Whiskey", PhoneticAlphabet.spell("KF0WNW"))
 }
 @Test fun standardSpellings() {
  assertEquals("Alfa Juliett X-ray Zulu", PhoneticAlphabet.spell("AJXZ"))
 }
 @Test fun ignoresPunctuationAndSeparatesWords() {
  assertEquals("Alfa / Bravo", PhoneticAlphabet.spell("A! B"))
 }
 @Test fun quizWraps() {
  assertEquals('A' to "Alfa", PhoneticAlphabet.quiz(26))
  assertEquals('Z' to "Zulu", PhoneticAlphabet.quiz(-1))
 }
 @Test(expected = IllegalArgumentException::class) fun rejectsHugeInput() {
  PhoneticAlphabet.spell("A".repeat(81))
 }
}
