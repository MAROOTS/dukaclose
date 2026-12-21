import { formatShortDate } from './dates'

/**
 * How a client reaches you to pay or ask. Put your phone number here (for example '0712 345 678') and every
 * banner says "contact Duka Close on 0712 345 678". Left empty, it says "contact Duka Close".
 */
export const SUPPORT_PHONE = '+254790940818'

const contact = () => (SUPPORT_PHONE ? `Duka Close on ${SUPPORT_PHONE}` : 'Duka Close')

/** Fired by the API client when the server refuses for subscription reasons, so the banner reloads at once. */
export const SUBSCRIPTION_EVENT = 'duka:subscription'

export const STATE_LABELS = {
    PENDING: 'Waiting',
    TRIAL: 'Trial',
    ACTIVE: 'Paying',
    GRACE: 'Grace',
    READ_ONLY: 'Read-only',
    SUSPENDED: 'Suspended',
    CANCELLED: 'Cancelled',
}

const TONES = {
    PENDING: 'bg-brass-500/15 text-ink',
    TRIAL: 'bg-forest-50 text-forest-800',
    ACTIVE: 'bg-forest-100 text-forest-800',
    GRACE: 'bg-brass-500/15 text-ink',
    READ_ONLY: 'bg-ledger-50 text-ledger-700',
    SUSPENDED: 'bg-ink/10 text-ink-soft',
    CANCELLED: 'bg-ink/10 text-ink-soft',
}

export const stateLabel = (state, billingExempt = false) =>
    billingExempt && state === 'ACTIVE' ? 'Never billed' : STATE_LABELS[state] ?? state

export const stateTone = (state) => TONES[state] ?? TONES.SUSPENDED

/** 0 -> "ends today", 1 -> "1 day left", 5 -> "5 days left" */
export function daysLeftText(days) {
    if (days === null || days === undefined) return ''
    if (days <= 0) return 'ends today'
    return days === 1 ? '1 day left' : `${days} days left`
}

/**
 * What the client's own screens say about their subscription, or null for nothing.
 * Owners hear about trials and renewals; cashiers only when something stops them working.
 * tone: info | warn | stop
 */
export function subscriptionBanner(sub, isOwner) {
    if (!sub || sub.billingExempt) return null
    const until = sub.coveredUntil ? formatShortDate(sub.coveredUntil) : null
    const days = sub.daysLeft

    switch (sub.state) {
        case 'TRIAL': {
            if (!isOwner) return null
            const soon = days !== null && days <= 7
            return {
                tone: 'info',
                title: days <= 0 ? 'Your free trial ends today' : `Free trial: ${daysLeftText(days)}`,
                text: soon
                    ? `To keep using Duka Close after ${until}, contact ${contact()} to pay.`
                    : `Everything is open to you until ${until}.`,
            }
        }
        case 'ACTIVE':
            if (!isOwner || days === null || days > 7) return null
            return {
                tone: 'info',
                title: days <= 0 ? 'Your paid time ends today' : `Your paid time ends on ${until}`,
                text: `Contact ${contact()} to renew, so nothing stops.`,
            }
        case 'GRACE':
            if (!isOwner) return null
            return {
                tone: 'warn',
                title: days <= 0 ? 'Last day before your shop becomes read-only' : `Your subscription ran out on ${until}`,
                text: days <= 0
                    ? `From tomorrow nothing new can be recorded. Contact ${contact()} today to renew.`
                    : `Everything still works for ${days === 1 ? '1 more day' : `${days} more days`}, then the shop `
                      + `becomes read-only. Contact ${contact()} to renew.`,
            }
        case 'READ_ONLY':
            return {
                tone: 'stop',
                title: 'Your subscription has ended',
                text: isOwner
                    ? `You can look at your records and finish today's close, but nothing new can be recorded. `
                      + `Contact ${contact()} to renew.`
                    : `You can look at records and finish today's close, but nothing new can be recorded. Tell the owner.`,
            }
        case 'PENDING':
            return {
                tone: 'stop',
                title: 'Waiting for approval',
                text: isOwner ? 'Your account is waiting for approval. We will call you soon.' : 'This shop is not open yet. Tell the owner.',
            }
        case 'CANCELLED':
            return {
                tone: 'stop',
                title: 'This account has been closed',
                text: isOwner ? `Contact ${contact()} to open it again.` : 'Tell the owner.',
            }
        default:
            return {
                tone: 'stop',
                title: 'This account is switched off',
                text: isOwner ? `Contact ${contact()} to switch it back on.` : 'Tell the owner.',
            }
    }
}
