package ir.zamandar.core.domain

import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.LoanDraft
import ir.zamandar.core.domain.model.LoanEditPlan
import ir.zamandar.core.domain.model.LoanInsights
import ir.zamandar.core.domain.model.Template
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class LoanInsightsTest {
    private val zone = ZoneId.of("Asia/Tehran")
    private val template = Template(id = "loan-test", name = "وام‌ها", kind = "loan", isBuiltIn = true)
    private val firstDue = PersianCalendar.jalaliToEpochDay(1405, 10, 2)
    private val now = LoanInsights.dueReminderMillis(firstDue, zone) - 10L * 24 * 3600 * 1000

    private fun fresh(count: Int = 12, amount: Double = 0.0) = LoanInsights.buildInstallments(
        template,
        LoanDraft(name = "وام آزمایشی", lender = "بانک ملی", category = "مسکن", principal = 39_000_000.0,
            installmentAmount = amount, installmentCount = count, firstDueEpochDay = firstDue, note = "یادداشت اول", remind = true),
        nowMillis = now, zone = zone
    )

    private fun apply(entries: List<Entry>, plan: LoanEditPlan): List<Entry> {
        val byId = entries.associateBy { it.id }.toMutableMap()
        plan.save.forEach { byId[it.id] = it }
        plan.removeIds.forEach { byId.remove(it) }
        return byId.values.toList()
    }

    @Test fun buildCreatesNumberedMonthlyScheduleWithReminders() {
        val rows = fresh()
        assertEquals(12, rows.size)
        val group = LoanInsights.groups(rows, template.id).single()
        assertEquals("وام آزمایشی", group.name)
        assertEquals("بانک ملی", group.lender)
        assertEquals("مسکن", group.category)
        assertEquals(39_000_000.0, group.principal, 0.0)
        assertEquals(3_250_000.0, group.installmentAmount, 0.0)
        assertEquals(39_000_000.0, group.totalAmount, 0.0)
        assertEquals(firstDue, group.installments.first().dateEpochDay)
        assertEquals(LoanInsights.addJalaliMonths(firstDue, 11), group.installments.last().dateEpochDay)
        assertEquals("12", LoanInsights.fieldOf(group.installments.first(), LoanInsights.F_COUNT))
        assertEquals("1", LoanInsights.fieldOf(group.installments.first(), LoanInsights.F_NUMBER))
        group.installments.forEach { row ->
            assertEquals(LoanInsights.dueReminderMillis(row.dateEpochDay, zone), row.reminderAtMillis)
            assertFalse(row.done)
        }
        assertTrue(LoanInsights.markPaid(rows.first(), firstDue).done)
    }

    @Test fun editIncreasesCountAndUpdatesMetadataWhilePreservingPaidInstallment() {
        val original = fresh()
        val originalSnapshot = original.toList()
        val paid = LoanInsights.markPaid(original.first(), paidEpochDay = firstDue - 2, nowMillis = now + 1000)
        val withPaid = listOf(paid) + original.drop(1)
        val before = LoanInsights.groups(withPaid, template.id).single()
        val newFirst = LoanInsights.addJalaliMonths(firstDue, 1)
        val plan = LoanInsights.editPlan(
            before,
            LoanDraft(name = "وام بازسازی‌شده", lender = "بانک مسکن", category = "خودرو", principal = 48_000_000.0,
                installmentAmount = 4_000_000.0, installmentCount = 14, firstDueEpochDay = newFirst,
                note = "یادداشت تازه", remind = true),
            nowMillis = now + 5000, zone = zone
        )
        assertNotNull(plan)
        plan!!
        assertEquals(14, plan.save.size)
        assertEquals(2, plan.addedCount)
        assertEquals(1, plan.keptPaidCount)
        assertTrue(plan.removeIds.isEmpty())

        val keptPaid = plan.save.first { it.id == paid.id }
        assertTrue(keptPaid.done)
        assertEquals(paid.dateEpochDay, keptPaid.dateEpochDay)
        assertEquals(3_250_000.0, keptPaid.amount!!, 0.0)
        assertEquals(Formatters.toPersianDigits("قسط 1 از 14 · وام بازسازی‌شده"), keptPaid.title)
        assertEquals(LoanInsights.fieldOf(paid, LoanInsights.F_NUMBER), LoanInsights.fieldOf(keptPaid, LoanInsights.F_NUMBER))
        assertEquals(LoanInsights.fieldOf(paid, LoanInsights.F_PAID_AT), LoanInsights.fieldOf(keptPaid, LoanInsights.F_PAID_AT))
        assertEquals("3250000", LoanInsights.fieldOf(keptPaid, LoanInsights.F_PAID_AMOUNT))
        assertEquals("وام بازسازی‌شده", LoanInsights.fieldOf(keptPaid, LoanInsights.F_LOAN_NAME))
        assertEquals("14", LoanInsights.fieldOf(keptPaid, LoanInsights.F_COUNT))

        val after = apply(withPaid, plan)
        val group = LoanInsights.groups(after, template.id).single()
        assertEquals(14, group.count)
        assertEquals(1, group.paidCount)
        assertEquals("وام بازسازی‌شده", group.name)
        assertEquals("بانک مسکن", group.lender)
        assertEquals("خودرو", group.category)
        assertEquals("یادداشت تازه", group.note)
        assertEquals(48_000_000.0, group.principal, 0.0)
        assertEquals(4_000_000.0, group.installmentAmount, 0.0)
        assertEquals(3_250_000.0, group.paidAmount, 0.0)
        // پرداخت تاریخی با مبلغ قدیمی ۳٫۲۵ میلیون انجام شده؛ ۱۳ قسط جدید هر کدام ۴ میلیون است.
        assertEquals(55_250_000.0, group.totalAmount, 0.0)
        assertEquals(52_000_000.0, group.remainingAmount, 0.0)
        assertEquals(13, group.remainingCount)
        val unpaid = group.installments.filter { !it.done }.sortedBy { LoanInsights.fieldOf(it, LoanInsights.F_NUMBER).toInt() }
        assertEquals(13, unpaid.size)
        unpaid.forEachIndexed { index, row ->
            val number = index + 2
            assertEquals(number.toString(), LoanInsights.fieldOf(row, LoanInsights.F_NUMBER))
            assertEquals(LoanInsights.addJalaliMonths(newFirst, number - 1), row.dateEpochDay)
            assertEquals(4_000_000.0, row.amount!!, 0.0)
            assertEquals(Formatters.toPersianDigits("قسط $number از 14 · وام بازسازی‌شده"), row.title)
            assertFalse(row.done)
            assertEquals("14", LoanInsights.fieldOf(row, LoanInsights.F_COUNT))
            assertEquals("48000000", LoanInsights.fieldOf(row, LoanInsights.F_PRINCIPAL))
            assertEquals(listOf("وام", "خودرو"), row.tags)
            assertEquals("بانک مسکن", row.shortText)
            assertEquals("یادداشت تازه", row.richText)
            assertEquals(LoanInsights.dueReminderMillis(row.dateEpochDay, zone), row.reminderAtMillis)
        }
        // اقساط پرداخت‌نشدهٔ قبلی با همان شناسه‌ها به‌روز شده‌اند و فقط دو قسط تازه اضافه شده است.
        val originalById = original.associateBy { it.id }
        assertEquals(12, plan.save.count { it.id in originalById })
        assertEquals(setOf("${group.id}-q13", "${group.id}-q14"), plan.save.filter { it.id !in originalById }.map { it.id }.toSet())
        assertTrue(plan.save.none { it.id in originalById && it == originalById[it.id] })
        // ورودی‌ها تغییر نکرده‌اند و پرداخت اصلی هم دست‌نخورده است.
        assertEquals(originalSnapshot, original)
        assertEquals(original.first(), original[0])
        assertTrue(paid.done && paid.amount == original.first().amount)
        // مبلغ قسط جاری از روی نخستین قسط پرداخت‌نشده خوانده می‌شود.
        assertEquals(4_000_000.0, LoanInsights.groups(plan.save, template.id).single().installmentAmount, 0.0)
    }

    @Test fun editReducesCountAndDeletesOnlyUnpaidExtras() {
        val original = fresh()
        val paidFirstThree = original.mapIndexed { index, entry -> if (index < 3) LoanInsights.markPaid(entry, paidEpochDay = firstDue + index, nowMillis = now + index) else entry }
        val group = LoanInsights.groups(paidFirstThree, template.id).single()
        assertEquals(3, LoanInsights.minimumEditableCount(group))
        val draft = LoanDraft(name = "وام کاهش‌یافته", category = "مسکن", principal = 30_000_000.0, installmentAmount = 0.0,
            installmentCount = 2, firstDueEpochDay = firstDue, note = "", remind = false)
        assertNull(LoanInsights.editPlan(group, draft, nowMillis = now + 9000, zone = zone))

        val plan = LoanInsights.editPlan(group, draft.copy(installmentCount = 3), nowMillis = now + 9000, zone = zone)!!
        assertEquals(3, plan.save.size)
        assertEquals(9, plan.removeIds.size)
        assertEquals(original.drop(3).map { it.id }.toSet(), plan.removeIds.toSet())
        assertTrue(plan.save.all { it.done && it.reminderAtMillis == null })
        plan.save.forEachIndexed { index, row ->
            assertEquals(original[index].id, row.id)
            assertEquals(original[index].amount!!, row.amount!!, 0.0)
            assertEquals(original[index].dateEpochDay, row.dateEpochDay)
            assertEquals(LoanInsights.fieldOf(paidFirstThree[index], LoanInsights.F_PAID_AT), LoanInsights.fieldOf(row, LoanInsights.F_PAID_AT))
            assertEquals("3", LoanInsights.fieldOf(row, LoanInsights.F_COUNT))
            assertEquals("وام کاهش‌یافته", LoanInsights.fieldOf(row, LoanInsights.F_LOAN_NAME))
        }
        val after = apply(paidFirstThree, plan)
        assertEquals(3, after.size)
        val reduced = LoanInsights.groups(after, template.id).single()
        assertEquals(3, reduced.count)
        assertEquals(3, reduced.paidCount)
        assertEquals(0, reduced.remainingCount)
        assertEquals(0.0, reduced.remainingAmount, 0.0)
        assertEquals(3_250_000.0, reduced.installmentAmount, 0.0)
        assertEquals(reduced.paidAmount, reduced.totalAmount, 0.0)
        assertTrue(original.take(3).all { originalPayment -> after.any { it.id == originalPayment.id && it.done } })
    }

    @Test fun editRemindersCanBeSwitchedOffRestoredAndMovedWithNewDate() {
        val original = fresh(count = 4)
        val group = LoanInsights.groups(original, template.id).single()
        val draft = LoanDraft(name = "وام", lender = "بانک ملی", category = "مسکن", principal = 39_000_000.0, installmentCount = 4,
            firstDueEpochDay = firstDue, note = "یادداشت اول", remind = false)
        val noReminders = LoanInsights.editPlan(group, draft, nowMillis = now + 1000, zone = zone)!!
        assertTrue(noReminders.save.all { it.reminderAtMillis == null })

        val restored = LoanInsights.editPlan(group, draft.copy(remind = true), nowMillis = now + 2000, zone = zone)!!
        assertEquals(original.map { it.reminderAtMillis }, restored.save.map { it.reminderAtMillis })

        // یادآور سفارشی و وضعیت «انجام‌شده» برای قسطی که تاریخش عوض نشده حفظ می‌شود.
        val custom = 1_900_000_000_000L
        val editedInput = original.mapIndexed { index, e -> if (index == 1) e.copy(reminderAtMillis = custom, reminderDone = true) else e }
        val customGroup = LoanInsights.groups(editedInput, template.id).single()
        val kept = LoanInsights.editPlan(customGroup, draft.copy(remind = true), nowMillis = now + 3000, zone = zone)!!
        val keptSecond = kept.save.first { LoanInsights.fieldOf(it, LoanInsights.F_NUMBER) == "2" }
        assertEquals(custom, keptSecond.reminderAtMillis)
        assertTrue(keptSecond.reminderDone)

        // با انتقال تاریخ سررسید، یادآور قبلی نباید روی تاریخ قدیمی باقی بماند.
        val shiftedFirst = LoanInsights.addJalaliMonths(firstDue, 2)
        val shifted = LoanInsights.editPlan(customGroup, draft.copy(remind = true, firstDueEpochDay = shiftedFirst), nowMillis = now + 4000, zone = zone)!!
        val movedSecond = shifted.save.first { LoanInsights.fieldOf(it, LoanInsights.F_NUMBER) == "2" }
        assertEquals(LoanInsights.addJalaliMonths(shiftedFirst, 1), movedSecond.dateEpochDay)
        assertEquals(LoanInsights.dueReminderMillis(movedSecond.dateEpochDay, zone), movedSecond.reminderAtMillis)
        assertFalse(movedSecond.reminderDone)
    }

    @Test fun deletingAllRowsRemovesLoanFromDocument() {
        val rows = fresh()
        val group = LoanInsights.groups(rows, template.id).single()
        val ids = group.installments.map { it.id }.toSet()
        val survivors = rows.filterNot { it.id in ids }
        assertTrue(LoanInsights.groups(survivors, template.id).isEmpty())
        assertEquals(0, LoanInsights.totals(LoanInsights.groups(rows.filterNot { it.id in ids }, template.id)).third)
        assertEquals(0, LoanInsights.groups(rows, template.id).single().paidCount)
    }

    @Test fun editRejectsInvalidCountsAndAmounts() {
        val rows = fresh(count = 3)
        val group = LoanInsights.groups(rows, template.id).single()
        val base = LoanDraft(name = "وام", principal = 3_000_000.0, installmentCount = 3, firstDueEpochDay = firstDue)
        assertNotNull(LoanInsights.editPlan(group, base, nowMillis = now + 1, zone = zone))
        assertNull(LoanInsights.editPlan(group, base.copy(installmentCount = 0), nowMillis = now + 1, zone = zone))
        assertNull(LoanInsights.editPlan(group, base.copy(installmentCount = 361), nowMillis = now + 1, zone = zone))
        assertNull(LoanInsights.editPlan(group, base.copy(principal = 0.0, installmentAmount = 0.0), nowMillis = now + 1, zone = zone))
        val explicit = LoanInsights.editPlan(group, base.copy(installmentAmount = 1_250_000.0), nowMillis = now + 1, zone = zone)!!
        assertTrue(explicit.save.all { it.amount == 1_250_000.0 })
    }
}
