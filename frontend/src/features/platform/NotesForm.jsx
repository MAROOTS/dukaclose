import { useState } from 'react'
import api from '../../api/client'
import Alert from '../../ui/Alert'
import Button from '../../ui/Button'

/** Your own notes on a client: when they pay, who to ask for. Only platform admins see them. */
export default function NotesForm({ client, busy, run }) {
    const saved = client.notes ?? ''
    const [notes, setNotes] = useState(saved)
    const [error, setError] = useState('')
    const changed = notes.trim() !== saved

    async function submit(event) {
        event.preventDefault()
        if (!changed) return
        setError('')
        const result = await run(() => api.put(`/platform/clients/${client.summary.businessId}/notes`, { notes: notes.trim() }), null)
        if (!result.ok && result.message) setError(result.message)
    }

    return (
        <form onSubmit={submit} className="space-y-3">
            {/* saved notes come back from the server and remount this form, so "changed" resets itself */}
            <label htmlFor="client-notes" className="sr-only">Notes</label>
            <textarea id="client-notes" rows={4} maxLength={500} value={notes} onChange={(e) => setNotes(e.target.value)}
                      placeholder="For example: pays on the 5th, ask for Wanjiru."
                      className="w-full rounded-xl border border-line-strong bg-surface px-4 py-3 text-base text-ink placeholder:text-ink-faint transition-shadow focus:border-forest-600 focus:outline-none focus:ring-4 focus:ring-forest-600/15" />
            {error && <Alert>{error}</Alert>}
            <div className="flex items-center justify-between gap-3">
                <span className="text-sm text-ink-faint">{notes.length} / 500</span>
                <Button type="submit" variant="quiet" className="border border-line-strong" disabled={!changed} loading={busy && changed}>
                    Save notes
                </Button>
            </div>
        </form>
    )
}
