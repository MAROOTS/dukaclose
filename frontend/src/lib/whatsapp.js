import { differenceInfo } from './closing'
import { formatBusinessDate, formatDateTime } from './dates'
import { formatKsh } from './money'

/** Opens WhatsApp with the message written. Nothing is sent until the person taps send there. No phone: they pick a chat. */
export const whatsappUrl = (text, phone = '') =>
    `https://wa.me/${phone.replace(/\D/g, '')}?text=${encodeURIComponent(text)}`

const longDay = (locale) => {
    const format = new Intl.DateTimeFormat(locale, { timeZone: 'Africa/Nairobi', day: 'numeric', month: 'long' })
    return (isoDate) => format.format(new Date(`${isoDate}T12:00:00+03:00`))
}

/** Every language says the same things in the same order. More than one deni is never listed one by one. */
const REMINDER = {
    sw: {
        day: longDay('sw-KE'),
        greeting: (customer, sender, shop) => `Habari ${customer}, ni ${sender} kutoka ${shop}.`,
        balance: (amount) => `Salio la deni lako ni ${amount}.`,
        allOverdue: (day) => `Lilipaswa kulipwa ${day}.`,
        oldestOverdue: (day) => `Sehemu ya zamani zaidi ilipaswa kulipwa ${day}.`,
        partOverdue: (amount, day) => `Kati ya hizo, ${amount} zilipaswa kulipwa kuanzia ${day}.`,
        due: (day) => `Tarehe ya kulipa ni ${day}.`,
        firstDue: (amount, day) => `Sehemu ya kwanza, ${amount}, tarehe yake ya kulipa ni ${day}.`,
        closing: 'Tafadhali tujulishe utalipa lini. Asante.',
    },
    en: {
        day: longDay('en-KE'),
        greeting: (customer, sender, shop) => `Habari ${customer}, this is ${sender} from ${shop}.`,
        balance: (amount) => `Your deni balance is ${amount}.`,
        allOverdue: (day) => `It was due on ${day}.`,
        oldestOverdue: (day) => `The oldest part was due on ${day}.`,
        partOverdue: (amount, day) => `Of that, ${amount} is overdue, from ${day}.`,
        due: (day) => `It is due on ${day}.`,
        firstDue: (amount, day) => `The first part, ${amount}, is due on ${day}.`,
        closing: 'Please let us know when you can pay. Asante.',
    },
}

/** A polite reminder for one customer: what they owe in all, and the date that matters most. */
export function reminderText({ customerName, senderName, shopName, debts, language }) {
    const words = REMINDER[language]
    const open = debts
        .filter((d) => !d.voided && d.balanceMinor > 0)
        .sort((a, b) => a.dueDate.localeCompare(b.dueDate))
    const sum = (list) => list.reduce((total, d) => total + d.balanceMinor, 0)
    const overdue = open.filter((d) => d.overdue)

    const when = () => {
        if (open.length === 0) return []
        const first = words.day(open[0].dueDate)
        const soonest = open.filter((d) => d.dueDate === open[0].dueDate)
        const oneDate = soonest.length === open.length
        if (overdue.length === open.length) return [oneDate ? words.allOverdue(first) : words.oldestOverdue(first)]
        if (overdue.length > 0) return [words.partOverdue(formatKsh(sum(overdue)), first)]
        return [oneDate ? words.due(first) : words.firstDue(formatKsh(sum(soonest)), first)]
    }

    return [
        words.greeting(customerName, senderName, shopName),
        words.balance(formatKsh(sum(open))),
        ...when(),
        words.closing,
    ].join(' ')
}

/**
 * The evening close as a message. Cashiers send it too and messages get forwarded, so it never holds cost or profit.
 * view is a ClosedDayView: the same thing the close itself and the past-day page receive.
 */
export function closeText(view) {
    const { sales, collections, refunds, money } = view.snapshot
    const line = (label, minor) => (minor > 0 ? [`${label}: ${formatKsh(minor)}`] : [])
    return [
        `*${view.shopName}*`,
        formatBusinessDate(view.businessDate),
        '',
        `*Sales: ${formatKsh(view.salesTotalMinor)}* (${sales.count} ${sales.count === 1 ? 'sale' : 'sales'})`,
        ...line('Cash', sales.cashMinor),
        ...line('Pochi', sales.pochiMinor),
        ...line('Till', sales.tillMinor),
        ...line('Deni', sales.deniMinor),
        '',
        ...line('Refunds', refunds?.totalMinor),
        ...line('Deni collected', collections.totalMinor),
        ...line('Expenses', money.operatingExpensesMinor),
        `Cash expected: ${formatKsh(view.expectedMinor)}`,
        `Cash counted: ${formatKsh(view.countedMinor)}`,
        `*Drawer: ${differenceInfo(view.differenceMinor).label}*`,
        ...(view.note ? [`Note: ${view.note}`] : []),
        '',
        `Closed by ${view.closedByName}, ${formatDateTime(view.closedAt)}`,
    ].join('\n')
}
