import { lazy, Suspense } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { AdminRoute, GuestRoute, ProtectedRoute } from './components/RouteGuards';
import ErrorBoundary from './components/ErrorBoundary';
import ScrollToTop from './components/ScrollToTop';
import FullPageLoader from './components/ui/FullPageLoader';
import MainLayout from './layouts/MainLayout';
import LoginPage from './pages/LoginPage';
import HomePage from './pages/HomePage';

// The two pages people land on (login, feed) are in the main bundle. Everything else is downloaded
// the first time it is opened, so nobody pays for the admin area or the chat before using them.
const RegisterPage = lazy(() => import('./pages/RegisterPage'));
const VerifyPage = lazy(() => import('./pages/VerifyPage'));
const ForgotPasswordPage = lazy(() => import('./pages/ForgotPasswordPage'));
const ResetPasswordPage = lazy(() => import('./pages/ResetPasswordPage'));

const ProfilePage = lazy(() => import('./pages/ProfilePage'));
const EditProfilePage = lazy(() => import('./pages/EditProfilePage'));
const FriendsPage = lazy(() => import('./pages/FriendsPage'));
const PostDetailPage = lazy(() => import('./pages/PostDetailPage'));
const GroupsPage = lazy(() => import('./pages/GroupsPage'));
const GroupPage = lazy(() => import('./pages/GroupPage'));
const ChatPage = lazy(() => import('./pages/ChatPage'));
const SearchPage = lazy(() => import('./pages/SearchPage'));
const CoursesPage = lazy(() => import('./pages/CoursesPage'));
const CoursePage = lazy(() => import('./pages/CoursePage'));
const QuestionsPage = lazy(() => import('./pages/QuestionsPage'));
const HashtagPage = lazy(() => import('./pages/HashtagPage'));
const SettingsPage = lazy(() => import('./pages/SettingsPage'));

const AdminLayout = lazy(() => import('./layouts/AdminLayout'));
const AdminDashboardPage = lazy(() => import('./pages/admin/AdminDashboardPage'));
const AdminStatisticsPage = lazy(() => import('./pages/admin/AdminStatisticsPage'));
const AdminReportsPage = lazy(() => import('./pages/admin/AdminReportsPage'));
const AdminAccountsPage = lazy(() => import('./pages/admin/AdminAccountsPage'));
const AdminPostsPage = lazy(() => import('./pages/admin/AdminPostsPage'));
const AdminGroupsPage = lazy(() => import('./pages/admin/AdminGroupsPage'));
const AdminCatalogPage = lazy(() => import('./pages/admin/AdminCatalogPage'));
const AdminLogsPage = lazy(() => import('./pages/admin/AdminLogsPage'));

export default function App() {
  const { pathname } = useLocation();
  return (
    // Last line of defence: a crash outside the layouts (auth pages, the layouts themselves). Pages inside
    // MainLayout and AdminLayout have their own boundary there, so the navigation stays usable.
    <ErrorBoundary resetKey={pathname}>
    <ScrollToTop />
    {/* Catches pages outside a layout (auth pages, the admin shell). Pages inside MainLayout and
        AdminLayout have their own Suspense there, so the navigation stays on screen while they load. */}
    <Suspense fallback={<FullPageLoader />}>
      <Routes>
        <Route element={<GuestRoute />}>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/verify" element={<VerifyPage />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
        </Route>

        <Route element={<ProtectedRoute />}>
          <Route element={<MainLayout />}>
            <Route path="/" element={<HomePage />} />
            <Route path="/users/:id" element={<ProfilePage />} />
            <Route path="/profile/edit" element={<EditProfilePage />} />
            <Route path="/friends" element={<FriendsPage />} />
            <Route path="/posts/:id" element={<PostDetailPage />} />
            <Route path="/groups" element={<GroupsPage />} />
            <Route path="/groups/:id" element={<GroupPage />} />
            <Route path="/messages" element={<ChatPage />} />
            <Route path="/messages/:id" element={<ChatPage />} />
            <Route path="/search" element={<SearchPage />} />
            <Route path="/courses" element={<CoursesPage />} />
            <Route path="/courses/:id" element={<CoursePage />} />
            <Route path="/questions" element={<QuestionsPage />} />
            <Route path="/hashtags/:tag" element={<HashtagPage />} />
            <Route path="/settings" element={<SettingsPage />} />
          </Route>

          {/* AdminRoute only hides the pages; the server's hasRole("ADMIN") is the real protection */}
          <Route element={<AdminRoute />}>
            <Route path="/admin" element={<AdminLayout />}>
              <Route index element={<AdminDashboardPage />} />
              <Route path="statistics" element={<AdminStatisticsPage />} />
              <Route path="reports" element={<AdminReportsPage />} />
              <Route path="accounts" element={<AdminAccountsPage />} />
              <Route path="posts" element={<AdminPostsPage />} />
              <Route path="groups" element={<AdminGroupsPage />} />
              <Route path="catalog" element={<AdminCatalogPage />} />
              {/* the old course list now lives in the catalog page */}
              <Route path="courses" element={<Navigate to="/admin/catalog?tab=courses" replace />} />
              <Route path="logs" element={<AdminLogsPage />} />
            </Route>
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Suspense>
    </ErrorBoundary>
  );
}
