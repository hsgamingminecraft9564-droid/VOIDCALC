package com.example.customcalculator.core.solver

import java.math.BigDecimal

/** One line of working shown to the student, for example "Sum of p1 x q0 = 110". */
data class Step(val text: String)

/** A computed answer and the working that produced it. The app shows the steps with every answer. */
data class Solution(val label: String, val answer: BigDecimal, val steps: List<Step>)

/** Thrown for invalid input or a failed self-check. The app shows the message and never a guessed answer. */
class SolverException(message: String) : IllegalArgumentException(message)
