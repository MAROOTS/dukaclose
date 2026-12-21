import { Link } from 'react-router-dom'
import { formatDateTime } from '../../lib/dates'
import { describeEvent } from '../../lib/platform'

/** The platform's own history. With showClient, each line names its client and links to it. */
export default function EventList({ events, showClient = false, empty = 'Nothing has happened yet.' }) {
    if (events.length === 0) return <p className="border-y border-line py-6 text-ink-soft">{empty}</p>

    return (
        <ul className="divide-y divide-line border-y border-line">
            {events.map((e) => (
                <li key={e.seq} className="py-4">
                    <p className="break-words font-medium">{describeEvent(e)}</p>
                    <p className="mt-0.5 text-sm text-ink-soft">
                        {formatDateTime(e.createdAt)}, {e.actorName}
                        {showClient && (
                            <>
                                {', '}
                                {e.businessId
                                    ? <Link to={`/platform/clients/${e.businessId}`} className="font-medium text-forest-700 hover:underline">{e.businessName}</Link>
                                    : 'all clients'}
                            </>
                        )}
                    </p>
                </li>
            ))}
        </ul>
    )
}
