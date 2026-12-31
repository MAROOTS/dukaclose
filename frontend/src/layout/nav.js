import {
    Building2, CalendarCheck, Home, LayoutDashboard, Moon, Package, Receipt, ShieldCheck, ShoppingCart, UserCog, Users, Wallet,
} from 'lucide-react'

/** tab: in the phone's bottom bar. Everything else is one tap away under More, with its hint. */
const NAV = [
    { to: '/', label: 'Home', icon: Home, end: true, tab: true },
    { to: '/owner', label: 'Overview', icon: LayoutDashboard, ownerOnly: true, hint: 'Sales, deni and profit in all your shops' },
    { to: '/sell', label: 'Sell', icon: ShoppingCart, tab: true },
    { to: '/sales', label: 'Sales', icon: Receipt, tab: true },
    { to: '/deni', label: 'Deni', icon: Users, tab: true },
    { to: '/close', label: 'Close day', icon: Moon, hint: 'Count the drawer and finish the day' },
    { to: '/stock', label: 'Stock', icon: Package, hint: 'What you sell, prices and what is left' },
    { to: '/money', label: 'Money', icon: Wallet, hint: 'Expenses, and other cash in or out' },
    { to: '/closes', label: 'Past days', icon: CalendarCheck, hint: 'Every day that was closed' },
    { to: '/staff', label: 'Staff', icon: UserCog, ownerOnly: true, hint: 'Add cashiers and reset passwords' },
    { to: '/shops', label: 'Shops', icon: Building2, ownerOnly: true, hint: 'Add a shop' },
    { to: '/platform', label: 'Platform', icon: ShieldCheck, adminOnly: true, hint: 'Clients, plans and payments' },
]

/** What this person may open. Someone who only runs the platform gets the console and nothing else. */
export function navFor({ isOwner, isPlatformAdmin, shops }) {
    const consoleOnly = isPlatformAdmin && !isOwner && shops.length === 0
    const items = consoleOnly
        ? NAV.filter((item) => item.adminOnly)
        : NAV.filter((item) => (!item.ownerOnly || isOwner) && (!item.adminOnly || isPlatformAdmin))
    return { consoleOnly, items }
}
