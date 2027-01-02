import { useId } from 'react'
import { X } from 'lucide-react'

/** A panel that slides over the page: at the bottom on phones, in the middle on wide screens. Open it with ref.current.showModal(). */
export default function Sheet({ ref, title, closeLabel = 'Close', lang, onClose, children }) {
    const titleId = useId()
    return (
        <dialog
            ref={ref}
            aria-labelledby={titleId}
            onClose={onClose}
            // a tap on the dark part around the panel lands on the dialog itself
            onClick={(e) => { if (e.target === e.currentTarget) e.currentTarget.close() }}
            className="no-print mx-auto mb-0 mt-auto max-h-[88dvh] w-full max-w-lg overflow-y-auto overscroll-contain rounded-t-3xl bg-surface p-0 text-ink backdrop:bg-ink/50 lg:my-auto lg:rounded-3xl"
        >
            <div className="p-6 pb-[max(1.5rem,env(safe-area-inset-bottom))] text-left">
                <div className="flex items-start justify-between gap-4">
                    <h2 id={titleId} lang={lang} className="min-w-0 break-words font-display text-2xl font-medium">{title}</h2>
                    <button type="button" aria-label={closeLabel} onClick={(e) => e.currentTarget.closest('dialog').close()}
                            className="-mr-2 -mt-1 flex h-11 w-11 shrink-0 items-center justify-center rounded-lg text-ink-soft hover:bg-ink/5">
                        <X className="h-5 w-5" aria-hidden="true" />
                    </button>
                </div>
                {children}
            </div>
        </dialog>
    )
}
