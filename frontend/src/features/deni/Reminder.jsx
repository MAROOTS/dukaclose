import { useAuth } from '../../auth/AuthContext'
import { LANGUAGES, useSavedLanguage } from '../../hooks/useSavedLanguage'
import { fullName } from '../../lib/names'
import { reminderText } from '../../lib/whatsapp'
import Segmented from '../../ui/Segmented'
import WhatsAppLink from '../../ui/WhatsAppLink'

/** Shows the reminder as it will read, and opens it in a WhatsApp chat with this customer. */
export default function Reminder({ shop, customer, debts }) {
    const { me } = useAuth()
    const [language, setLanguage] = useSavedLanguage('duka.reminderLanguage')

    const text = reminderText({
        customerName: customer.name,
        senderName: fullName(me.user.displayName),
        shopName: shop.name,
        debts,
        language,
    })

    return (
        <div className="max-w-md rounded-2xl border border-line bg-surface p-5">
            <Segmented label="Message language" options={LANGUAGES} value={language} onChange={setLanguage} />
            <p lang={language} className="mt-4 leading-7">{text}</p>
            <WhatsAppLink text={text} phone={customer.phone} variant="primary" className="mt-5">Remind on WhatsApp</WhatsAppLink>
            <p className="mt-3 text-sm text-ink-soft">You can change the words in WhatsApp. Nothing is sent until you tap send.</p>
        </div>
    )
}
