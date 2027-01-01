import { useId, useRef } from 'react'
import { CircleHelp, X } from 'lucide-react'
import { useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { LANGUAGES, useSavedLanguage } from '../hooks/useSavedLanguage'
import { helpFor, questionText } from '../lib/help'
import { fullName } from '../lib/names'
import { SUPPORT_PHONE } from '../lib/subscription'
import Segmented from '../ui/Segmented'
import WhatsAppLink from '../ui/WhatsAppLink'

const WORDS = {
    en: { close: 'Close help', ask: 'Still stuck?', button: 'Ask us on WhatsApp', note: 'The message already says which page you are on. Add your question and tap send.' },
    sw: { close: 'Funga msaada', ask: 'Bado umekwama?', button: 'Tuulize kwa WhatsApp', note: 'Ujumbe tayari unasema uko kwenye ukurasa gani. Ongeza swali lako kisha utume.' },
}

/** "Tap **Open day**" with the name in bold. The text is ours, never typed by a user. */
function Rich({ text }) {
    return text.split('**').map((part, i) => (i % 2 ? <strong key={i} className="font-semibold text-ink">{part}</strong> : part))
}

/** The Help button and what it opens: the steps for this page, and a way to ask a person. */
export default function Help({ className }) {
    const { me, selectedShop, isOwner } = useAuth()
    const { pathname } = useLocation()
    const [language, setLanguage] = useSavedLanguage('duka.helpLanguage')
    const dialog = useRef(null)
    const titleId = useId()

    // In a shop, what counts is the role there. Without one, whether they own a business
    const owner = selectedShop ? selectedShop.role === 'OWNER' : isOwner
    const { title, steps, tip } = helpFor(pathname, language, owner)
    const words = WORDS[language]
    const question = questionText({
        language, page: helpFor(pathname, 'en', owner).title, shopName: selectedShop?.name,
        name: fullName(me.user.displayName), isOwner: owner,
    })

    return (
        <>
            <button type="button" onClick={() => dialog.current.showModal()} className={className}>
                <CircleHelp className="h-4.5 w-4.5 shrink-0" aria-hidden="true" /> Help
            </button>

            <dialog
                ref={dialog}
                aria-labelledby={titleId}
                // a tap on the dark part around the panel lands on the dialog itself
                onClick={(e) => { if (e.target === dialog.current) dialog.current.close() }}
                className="no-print mx-auto mb-0 mt-auto max-h-[88dvh] w-full max-w-lg overflow-y-auto overscroll-contain rounded-t-3xl bg-surface p-0 text-ink backdrop:bg-ink/50 lg:my-auto lg:rounded-3xl"
            >
                <div className="p-6 pb-[max(1.5rem,env(safe-area-inset-bottom))] text-left">
                    <div className="flex items-start justify-between gap-4">
                        <h2 id={titleId} lang={language} className="font-display text-2xl font-medium">{title}</h2>
                        <button type="button" aria-label={words.close} onClick={() => dialog.current.close()}
                                className="-mr-2 -mt-1 flex h-11 w-11 shrink-0 items-center justify-center rounded-lg text-ink-soft hover:bg-ink/5">
                            <X className="h-5 w-5" aria-hidden="true" />
                        </button>
                    </div>
                    <div className="mt-4"><Segmented label="Language" options={LANGUAGES} value={language} onChange={setLanguage} /></div>

                    <div lang={language}>
                        <ol className="mt-6 space-y-4">
                            {steps.map((step, i) => (
                                <li key={step} className="flex gap-3">
                                    <span aria-hidden="true" className="w-5 shrink-0 font-display text-xl leading-7 tabular-nums text-forest-700">{i + 1}</span>
                                    <p className="leading-7 text-ink-soft"><Rich text={step} /></p>
                                </li>
                            ))}
                        </ol>
                        {tip && <p className="mt-6 border-l-2 border-brass-500 pl-4 leading-7 text-ink-soft"><Rich text={tip} /></p>}

                        {SUPPORT_PHONE && (
                            <div className="mt-8 border-t border-line pt-6">
                                <h3 className="font-semibold">{words.ask}</h3>
                                <p className="mt-1 text-sm text-ink-soft">{words.note}</p>
                                <WhatsAppLink text={question} phone={SUPPORT_PHONE} className="mt-4">{words.button}</WhatsAppLink>
                            </div>
                        )}
                    </div>
                </div>
            </dialog>
        </>
    )
}
