package com.plzweightme.core

/** The weekly summary as a Discord message, made to be read at a glance. */
object Message {
    private const val GREEN = 0x98971A
    private const val ORANGE = 0xFE8019

    fun json(s: Summary, goal: Goal?): String {
        val now = s.latest.grams
        val lines = listOfNotNull(
            "# ${Kg.text(now)}",
            s.change?.let { "**${Kg.change(it)}** vs last week" },
            goal?.let { if (it.reached(now)) "**Goal reached!**" else "**${Kg.text(it.left(now))}** to go" },
        )
        return """{"allowed_mentions":{"parse":[]},"embeds":[{""" +
            """"description":"${lines.joinToString("\\n")}",""" +
            """"color":${color(s, goal)},""" +
            """"footer":{"text":"${span(s.from, s.to)}"}}]}"""
    }

    /** The stripe at the side: orange while the average moves away from the goal. */
    private fun color(s: Summary, goal: Goal?): Int {
        if (goal == null || goal.reached(s.latest.grams)) return GREEN
        return if (s.change != null && goal.isAway(s.change)) ORANGE else GREEN
    }
}
