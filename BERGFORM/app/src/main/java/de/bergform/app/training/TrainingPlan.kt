package de.bergform.app.training

data class Workout(val week: Int, val day: String, val title: String, val description: String, val minutes: Int, val intervals: List<Pair<Int,Int>> = emptyList())
object TrainingPlan {
    fun all(): List<Workout> = (1..8).flatMap { w ->
        val base = 35 + (w-1)*5
        listOf(
            Workout(w,"Montag","Grundlage Ergometer","Locker bis moderat, gleichmäßige Trittfrequenz.",base),
            Workout(w,"Mittwoch","Bergintervalle","Aufwärmen, kräftige Intervalle, lockeres Ausfahren.",base+10, listOf(5 to 2, 5 to 2, 5 to 2)),
            Workout(w,"Freitag","Mountainbike","Technik und längere gleichmäßige Belastung.",base+15),
            Workout(w,"Sonntag","Regeneration","Sehr locker oder vollständige Pause.",20)
        )
    }
}
