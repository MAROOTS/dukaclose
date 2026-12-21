import { useState } from 'react'
import EventList from '../../features/platform/EventList'
import { useGet } from '../../hooks/useGet'
import Alert from '../../ui/Alert'
import Button from '../../ui/Button'
import Spinner from '../../ui/Spinner'

const STEP = 50
const MOST = 200   // the server never returns more than this

export default function HistoryPage() {
    const [limit, setLimit] = useState(STEP)
    const { data, loading, error } = useGet('/platform/events', { limit })

    return (
        <div>
            <h1 className="font-display text-4xl font-medium tracking-tight">History</h1>
            <p className="mt-2 text-ink-soft">Everything done in this console, by whom and when, newest first. Nothing here can be changed.</p>
            {error && <div className="mt-6"><Alert>{error}</Alert></div>}
            {loading && !data && <Spinner />}
            {data && (
                <div className="mt-8">
                    <EventList events={data} showClient />
                    {data.length === limit && limit < MOST && (
                        <div className="mt-6">
                            <Button variant="quiet" loading={loading} onClick={() => setLimit(Math.min(limit + STEP, MOST))}
                                    className="border border-line-strong">
                                Show more
                            </Button>
                        </div>
                    )}
                </div>
            )}
        </div>
    )
}
