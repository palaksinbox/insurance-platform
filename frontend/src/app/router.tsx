import { createBrowserRouter } from 'react-router'
import { Layout } from './Layout'
import { DashboardPage } from '../features/dashboard/pages/DashboardPage'
import { NewQuotePage } from '../features/quotes/pages/NewQuotePage'
import { PolicyListPage } from '../features/policies/pages/PolicyListPage'
import { PolicyDetailPage } from '../features/policies/pages/PolicyDetailPage'
import { ClaimsPage } from '../features/claims/pages/ClaimsPage'
import { ReportClaimPage } from '../features/claims/pages/ReportClaimPage'
import { NotFoundPage } from './NotFoundPage'

export const router = createBrowserRouter([
  {
    path: '/',
    element: <Layout />,
    children: [
      { index: true, element: <DashboardPage /> },
      { path: 'quotes/new', element: <NewQuotePage /> },
      { path: 'policies', element: <PolicyListPage /> },
      { path: 'policies/:id', element: <PolicyDetailPage /> },
      { path: 'claims', element: <ClaimsPage /> },
      { path: 'claims/new', element: <ReportClaimPage /> },
      { path: 'claims/:id', element: <ClaimsPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
])
