import { addDays, formatShortDate } from './dates'
import { formatKsh } from './money'
import { formatPhone } from './phone'
import { daysLeftText } from './subscription'

/** Today's date in Nairobi, "2026-12-21": the same calendar the server uses. */
export const todayInNairobi = () =>
    new Intl.DateTimeFormat('en-CA', { timeZone: 'Africa/Nairobi' }).format(new Date())

const later = (a, b) => (!a ? b : !b ? a : a > b ? a : b)

/** The last day a client is covered, by trial or payment. */
export const coveredUntil = (summary) => later(summary.trialEndsOn, summary.paidUntil)

/** "STARTER" -> "Starter" */
export const titleCase = (code) => (code ? code.charAt(0) + code.slice(1).toLowerCase() : '')

/** "1 of 3 shops", "4 shops, no limit" */
export function shopUse(shopCount, maxShops) {
    if (maxShops === null || maxShops === undefined) return `${shopCount} ${shopCount === 1 ? 'shop' : 'shops'}, no limit`
    return `${shopCount} of ${maxShops} ${maxShops === 1 ? 'shop' : 'shops'}`
}

/** One line on where a client stands, for the client list and the client page. */
export function standing(summary) {
    const covered = coveredUntil(summary)
    switch (summary.state) {
        case 'PENDING':
            return 'Waiting for your approval'
        case 'TRIAL':
            return `Trial to ${formatShortDate(summary.trialEndsOn)}, ${daysLeftText(summary.daysLeft)}`
        case 'ACTIVE':
            return summary.billingExempt
                ? ''                                   // the "Never billed" badge already says it all
                : `Paid to ${formatShortDate(summary.paidUntil)}, ${daysLeftText(summary.daysLeft)}`
        case 'GRACE':
            return `Ran out ${formatShortDate(covered)}, ${summary.daysLeft <= 0 ? 'last day of grace' : `${summary.daysLeft} grace days left`}`
        case 'READ_ONLY':
            return covered ? `Ran out ${formatShortDate(covered)}` : 'Never had a trial or payment'
        case 'SUSPENDED':
            return 'Switched off by you'
        case 'CANCELLED':
            return 'Closed'
        default:
            return ''
    }
}

/** "2027-01-31" + 1 month -> "2027-02-28", the way the server counts months. */
export function addMonths(isoDate, months) {
    const [y, m, d] = isoDate.split('-').map(Number)
    const target = new Date(Date.UTC(y, m - 1 + months, 1))
    const lastDay = new Date(Date.UTC(target.getUTCFullYear(), target.getUTCMonth() + 1, 0)).getUTCDate()
    target.setUTCDate(Math.min(d, lastDay))
    return target.toISOString().slice(0, 10)
}

/**
 * The period a new payment will cover, worked out the way the server does: from the day after the client's cover
 * ends, or from today when they are already past grace. Only a preview: the server decides and the result shows it.
 */
export function paymentPeriod(summary, months, today, graceDays) {
    const covered = coveredUntil(summary)
    const stillCovered = covered && covered >= addDays(today, -Math.max(graceDays, 0))
    const from = stillCovered ? addDays(covered, 1) : today
    return { from, to: addDays(addMonths(from, months), -1) }
}

export const METHODS = [
    { value: 'MPESA', label: 'M-Pesa' },
    { value: 'CASH', label: 'Cash' },
    { value: 'BANK', label: 'Bank' },
    { value: 'OTHER', label: 'Other' },
]

const methodLabel = (method) => METHODS.find((m) => m.value === method)?.label ?? method

export const SETTINGS = [
    {
        key: 'trial_days',
        label: 'Free trial length',
        unit: 'days',
        min: 0,
        max: 90,
        hint: 'The trial a client gets when you approve them, and the usual trial when you create one. Trials already running do not change.',
    },
    {
        key: 'grace_days',
        label: 'Grace after time runs out',
        unit: 'days',
        min: 0,
        max: 30,
        hint: 'How long everything keeps working, with a warning, after a trial or paid time ends. A change applies to every client at once.',
    },
    {
        key: 'require_approval',
        label: 'New signups',
        options: [
            { value: 'true', label: 'Wait for my approval' },
            { value: 'false', label: 'Start the trial at once' },
        ],
        hint: 'What happens when a shop signs up at close.digiduka.co.ke/signup. Waiting lets you call them first and turn down made-up signups.',
    },
]

function settingValue(key, value) {
    const setting = SETTINGS.find((s) => s.key === key)
    if (setting?.options) return setting.options.find((o) => o.value === String(value))?.label.toLowerCase() ?? value
    return setting?.unit ? `${value} ${setting.unit}` : value
}

const shopsText = (n) => (n === null || n === undefined ? 'no limit' : `${n} ${n === 1 ? 'shop' : 'shops'}`)
const priceText = (minor) => (minor === null || minor === undefined ? 'no price' : `${formatKsh(minor)} a month`)

function planChanges(before = {}, after = {}) {
    const parts = []
    if (before.name !== after.name) parts.push(`renamed to ${after.name}`)
    if (before.maxShops !== after.maxShops) parts.push(`${shopsText(before.maxShops)} to ${shopsText(after.maxShops)}`)
    if (before.monthlyPriceMinor !== after.monthlyPriceMinor) {
        parts.push(`${priceText(before.monthlyPriceMinor)} to ${priceText(after.monthlyPriceMinor)}`)
    }
    if (before.active !== after.active) parts.push(after.active ? 'offered again' : 'no longer offered')
    return parts.length ? parts.join(', ') : 'saved with no change'
}

const date = (iso) => (iso ? formatShortDate(iso) : '?')

/** One line for one platform event. */
export function describeEvent(event) {
    const d = event.details ?? {}
    switch (event.kind) {
        case 'CLIENT_CREATED':
            return `Created on the ${titleCase(d.plan)} plan, ${d.billingExempt ? 'never billed' : `trial to ${date(d.trialEndsOn)}`}`
        case 'CLIENT_SIGNED_UP':
            return `Signed up on the ${titleCase(d.plan)} plan, ${d.waitsForApproval ? 'waiting for approval' : 'trial started at once'}`
        case 'CLIENT_DECLINED': {
            const phones = (d.phonesFreed ?? []).map(formatPhone)
            return `Declined: ${d.reason}${phones.length ? `. ${phones.join(', ')} can sign up again` : ''}`
        }
        case 'CLIENT_APPROVED':
            return `Approved, trial to ${date(d.trialEndsOn)}`
        case 'PLAN_CHANGED':
            return `Moved from ${titleCase(d.from)} to ${titleCase(d.to)}`
        case 'TRIAL_EXTENDED':
            return `Trial extended by ${d.days} ${d.days === 1 ? 'day' : 'days'}, to ${date(d.to)}`
        case 'PAYMENT_RECORDED':
            return `${formatKsh(d.amountMinor)} by ${methodLabel(d.method)}${d.reference ? ` (${d.reference})` : ''}, `
                + `covers ${date(d.periodFrom)} to ${date(d.periodTo)}`
        case 'CLIENT_SUSPENDED':
            return `Suspended: ${d.reason}`
        case 'CLIENT_CANCELLED':
            return `Cancelled: ${d.reason}`
        case 'CLIENT_REACTIVATED':
            return `Switched back on${d.from ? ` (was ${d.from.toLowerCase()})` : ''}`
        case 'OWNER_PASSWORD_RESET':
            return `Temporary password given to ${d.owner}`
        case 'NOTE_CHANGED':
            return d.notes ? 'Notes changed' : 'Notes cleared'
        case 'SETTING_CHANGED': {
            const label = SETTINGS.find((s) => s.key === d.setting)?.label ?? d.setting
            return `${label}: ${settingValue(d.setting, d.from)} to ${settingValue(d.setting, d.to)}`
        }
        case 'PLAN_EDITED':
            return `${titleCase(d.plan)} plan: ${planChanges(d.before, d.after)}`
        default:
            return event.kind
    }
}
