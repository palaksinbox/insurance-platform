import { Link } from 'react-router'
import { PageHeader } from '../shared/ui'

export function NotFoundPage() {
  return (
    <>
      <PageHeader title="Page not found" subtitle="That address does not exist." />
      <Link to="/">Back to the dashboard</Link>
    </>
  )
}
