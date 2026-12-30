import { MessageCircle } from 'lucide-react'
import { whatsappUrl } from '../lib/whatsapp'
import { buttonClass } from './Button'

/** Looks like a button, opens WhatsApp in its own tab or app with the message already written. */
export default function WhatsAppLink({ text, phone, variant = 'quiet', className = '', children }) {
    return (
        <a
            href={whatsappUrl(text, phone)}
            target="_blank"
            rel="noopener noreferrer"
            className={`${buttonClass(variant)} ${variant === 'quiet' ? 'border border-line-strong' : ''} no-print ${className}`}
        >
            <MessageCircle className="h-4 w-4" aria-hidden="true" /> {children}
        </a>
    )
}
