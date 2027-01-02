import { Navigate, Route, Routes } from 'react-router-dom'
import { RequireApproved, RequireAuth, RequireOwner, RequirePlatformAdmin } from './auth/Guards'
import AppLayout from './layout/AppLayout'
import HomePage from './pages/HomePage'
import LoginPage from './pages/LoginPage'
import SignupPage from './pages/SignupPage'
import ShopsPage from './pages/ShopsPage'
import InventoryPage from './pages/InventoryPage'
import ItemPage from './pages/ItemPage'
import NewItemPage from './pages/NewItemPage'
import NewProductPage from './pages/NewProductPage'
import ProductPage from './pages/ProductPage'
import ImportPage from './pages/ImportPage'
import SalePage from './pages/SalePage'
import SalesPage from './pages/SalesPage'
import SellPage from './pages/SellPage'
import CustomerPage from './pages/CustomerPage'
import DeniPage from './pages/DeniPage'
import MoneyPage from './pages/MoneyPage'
import MorePage from './pages/MorePage'
import ClosedDayPage from './pages/ClosedDayPage'
import CloseDayPage from './pages/CloseDayPage'
import ClosesPage from './pages/ClosesPage'
import OwnerLayout from './layout/OwnerLayout'
import AuditPage from './pages/AuditPage'
import CloseBoardPage from './pages/CloseBoardPage'
import DeniAgeingPage from './pages/DeniAgeingPage'
import LowStockPage from './pages/LowStockPage'
import OverviewPage from './pages/OverviewPage'
import RecordsPage from './pages/RecordsPage'
import ChangePasswordPage from "./pages/ChangePasswordPage";
import StaffPage from "./pages/StaffPage";
import PlatformLayout from './layout/PlatformLayout'
import PlatformClientsPage from './pages/platform/ClientsPage'
import PlatformClientPage from './pages/platform/ClientPage'
import PlatformNewClientPage from './pages/platform/NewClientPage'
import PlatformPlansPage from './pages/platform/PlansPage'
import PlatformSettingsPage from './pages/platform/SettingsPage'
import PlatformHistoryPage from './pages/platform/HistoryPage'

export default function App() {
    return (
        <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/signup" element={<SignupPage />} />
            <Route element={<RequireAuth />}>
                <Route path="account/password-required" element={<ChangePasswordPage standalone />} />
                <Route element={<RequireApproved />}>
                    <Route element={<AppLayout />}>
                        <Route index element={<HomePage />} />
                        <Route path="stock" element={<InventoryPage />} />
                        <Route path="stock/:itemId" element={<ItemPage />} />
                        <Route path="stock/product/:productId" element={<ProductPage />} />
                        <Route element={<RequireOwner />}>
                            <Route path="stock/new" element={<NewItemPage />} />
                            <Route path="stock/new/sizes" element={<NewProductPage />} />
                            <Route path="stock/import" element={<ImportPage />} />
                            <Route path="shops" element={<ShopsPage />} />
                                <Route element={<OwnerLayout />}>
                                <Route path="owner" element={<OverviewPage />} />
                                <Route path="owner/closes" element={<CloseBoardPage />} />
                                <Route path="owner/deni" element={<DeniAgeingPage />} />
                                <Route path="owner/stock" element={<LowStockPage />} />
                                <Route path="owner/records/:kind" element={<RecordsPage />} />
                                <Route path="owner/audit" element={<AuditPage />} />
                            </Route>
                            <Route path="staff" element={<StaffPage />} />
                        </Route>
                        <Route path="sell" element={<SellPage />} />
                        <Route path="sales" element={<SalesPage />} />
                        <Route path="sales/:saleId" element={<SalePage />} />
                        <Route path="deni" element={<DeniPage />} />
                        <Route path="deni/:customerId" element={<CustomerPage />} />
                        <Route path="money" element={<MoneyPage />} />
                        <Route path="close" element={<CloseDayPage />} />
                        <Route path="closes" element={<ClosesPage />} />
                        <Route path="closes/:date" element={<ClosedDayPage />} />
                        <Route path="more" element={<MorePage />} />
                        <Route path="account/password" element={<ChangePasswordPage />} />
                        <Route element={<RequirePlatformAdmin />}>
                            <Route element={<PlatformLayout />}>
                                <Route path="platform" element={<PlatformClientsPage />} />
                                <Route path="platform/clients/new" element={<PlatformNewClientPage />} />
                                <Route path="platform/clients/:businessId" element={<PlatformClientPage />} />
                                <Route path="platform/plans" element={<PlatformPlansPage />} />
                                <Route path="platform/settings" element={<PlatformSettingsPage />} />
                                <Route path="platform/history" element={<PlatformHistoryPage />} />
                            </Route>
                        </Route>
                    </Route>
                </Route>
            </Route>
            <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
    )
}