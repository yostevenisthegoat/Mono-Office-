package com.example.monooffice.features.suite

import com.example.monooffice.core.database.ContactEntity
import com.example.monooffice.core.database.MailMessageEntity
import com.example.monooffice.core.database.MailRuleEntity
import com.example.monooffice.core.database.ProjectTaskItem

object MailRuleEngine {

    fun matchesRule(msg: MailMessageEntity, rule: MailRuleEntity): Boolean {
        if (!rule.enabled || rule.matchValue.isBlank()) return false
        val needle = rule.matchValue.trim().lowercase()
        val haystack = when (rule.matchField.uppercase()) {
            "FROM" -> msg.fromAddress
            "SUBJECT" -> msg.subject
            "BODY" -> msg.body
            else -> "${msg.fromAddress} ${msg.subject} ${msg.body}"
        }.lowercase()
        return haystack.contains(needle)
    }

    fun applyRulesToMessage(msg: MailMessageEntity, rules: List<MailRuleEntity>): MailMessageEntity {
        var current = msg
        rules.forEach { rule ->
            if (matchesRule(current, rule)) {
                current = when (rule.actionType.uppercase()) {
                    "MOVE_FOLDER" -> current.copy(folder = rule.targetFolder.ifBlank { "ARCHIVE" })
                    "STAR" -> current.copy(isStarred = true)
                    "MARK_READ" -> current.copy(isRead = true)
                    else -> current
                }
            }
        }
        return current
    }
}

object ContactMergeHelper {

    fun findDuplicateClusters(contacts: List<ContactEntity>): List<List<ContactEntity>> {
        val used = mutableSetOf<String>()
        val clusters = mutableListOf<List<ContactEntity>>()

        for (i in contacts.indices) {
            val base = contacts[i]
            if (base.id in used) continue
            val group = mutableListOf(base)
            for (j in (i + 1) until contacts.size) {
                val other = contacts[j]
                if (other.id in used) continue
                if (isLikelyDuplicate(base, other)) {
                    group.add(other)
                }
            }
            if (group.size > 1) {
                group.forEach { used.add(it.id) }
                clusters.add(group)
            }
        }
        return clusters
    }

    private fun isLikelyDuplicate(a: ContactEntity, b: ContactEntity): Boolean {
        val nameMatch = a.fullName.trim().isNotEmpty() &&
            a.fullName.trim().equals(b.fullName.trim(), ignoreCase = true)
        val emailMatch = a.email.trim().isNotEmpty() &&
            a.email.trim().equals(b.email.trim(), ignoreCase = true)
        val phoneA = a.phone.filter(Char::isDigit)
        val phoneB = b.phone.filter(Char::isDigit)
        val phoneMatch = phoneA.length >= 6 && phoneA == phoneB
        return nameMatch || emailMatch || phoneMatch
    }

    fun mergeCluster(cluster: List<ContactEntity>): ContactEntity {
        require(cluster.isNotEmpty())
        val primary = cluster.first()
        return ContactEntity(
            id = primary.id,
            fullName = cluster.firstNotNullOfOrNull { it.fullName.trim().takeIf(String::isNotEmpty) } ?: primary.fullName,
            phone = cluster.firstNotNullOfOrNull { it.phone.trim().takeIf(String::isNotEmpty) } ?: "",
            email = cluster.firstNotNullOfOrNull { it.email.trim().takeIf(String::isNotEmpty) } ?: "",
            organization = cluster.firstNotNullOfOrNull { it.organization.trim().takeIf(String::isNotEmpty) } ?: "",
            address = cluster.firstNotNullOfOrNull { it.address.trim().takeIf(String::isNotEmpty) } ?: "",
            groupName = cluster.firstNotNullOfOrNull { it.groupName.trim().takeIf { g -> g.isNotEmpty() && g != "General" } } ?: primary.groupName,
            notes = cluster.map { it.notes.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(" | "),
            updatedAt = System.currentTimeMillis()
        )
    }
}

object ProjectScheduleEngine {

    fun computeCriticalPathIds(tasks: List<ProjectTaskItem>): Set<String> {
        if (tasks.isEmpty()) return emptySet()
        val byId = tasks.associateBy { it.id }
        val memo = mutableMapOf<String, Pair<Int, List<String>>>()
        val visiting = mutableSetOf<String>()

        fun longestTo(id: String): Pair<Int, List<String>> {
            memo[id]?.let { return it }
            if (id in visiting) return 0 to emptyList()
            visiting.add(id)
            val task = byId[id] ?: return 0 to emptyList()
            val dur = task.durationDays.coerceAtLeast(1)
            val dep = task.dependsOnId?.takeIf { byId.containsKey(it) }
            val result = if (dep != null) {
                val (prevLen, prevChain) = longestTo(dep)
                (prevLen + dur) to (prevChain + task.id)
            } else {
                (task.startDay.coerceAtLeast(1) - 1 + dur) to listOf(task.id)
            }
            visiting.remove(id)
            memo[id] = result
            return result
        }

        var bestLen = -1
        var bestChain = emptyList<String>()
        tasks.forEach { t ->
            val (len, chain) = longestTo(t.id)
            if (len > bestLen) {
                bestLen = len
                bestChain = chain
            }
        }
        return bestChain.toSet()
    }

    fun exportScheduleToCsv(tasks: List<ProjectTaskItem>, criticalIds: Set<String>): String {
        val byId = tasks.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("Task,StartDay,DurationDays,ProgressPercent,Assignee,Milestone,DependsOn,CriticalPath")
        tasks.forEach { t ->
            val depName = byId[t.dependsOnId]?.name ?: ""
            val crit = if (t.id in criticalIds) "YES" else "NO"
            fun esc(v: String) = "\"" + v.replace("\"", "\"\"") + "\""
            sb.appendLine(
                "${esc(t.name)},${t.startDay},${t.durationDays},${t.progressPercent},${esc(t.assignee)},${t.isMilestone},${esc(depName)},$crit"
            )
        }
        return sb.toString()
    }
}
