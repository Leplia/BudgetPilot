import type { ReactNode } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AppProvider, useApp } from './context/AppContext';
import { RatesProvider } from './context/RatesContext';
import { Layout } from './components/Layout';
import { ForgotPasswordPage, LoginPage, RegisterPage, ResetPasswordPage, VerifyEmailPage } from './pages/AuthPages';
import { OnboardingPage } from './pages/OnboardingPage';
import { DashboardPage } from './pages/DashboardPage';
import { GroupsPage } from './pages/GroupsPage';
import { GroupPage } from './pages/GroupPage';
import { RequestsPage } from './pages/RequestsPage';
import { TripsPage } from './pages/TripsPage';
import { CalendarPage } from './pages/CalendarPage';
import { CurrencyPage } from './pages/CurrencyPage';
import { AnalyticsPage } from './pages/AnalyticsPage';
import { ProfilePage } from './pages/ProfilePage';
import { HelpPage, NotFoundPage, NotificationsPage } from './pages/MiscPages';

function BootLoader() {
  return (
    <div className="page-loader full">
      <span className="spinner" /> Загрузка…
    </div>
  );
}

function RequireAuth({ children }: { children: ReactNode }) {
  const { currentUser, booting } = useApp();
  if (booting) return <BootLoader />;
  return currentUser ? <>{children}</> : <Navigate to="/login" replace />;
}

function GuestOnly({ children }: { children: ReactNode }) {
  const { currentUser, booting } = useApp();
  if (booting) return <BootLoader />;
  return currentUser ? <Navigate to="/" replace /> : <>{children}</>;
}

export default function App() {
  return (
    <AppProvider>
      <RatesProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<GuestOnly><LoginPage /></GuestOnly>} />
            <Route path="/register" element={<GuestOnly><RegisterPage /></GuestOnly>} />
            <Route path="/forgot-password" element={<GuestOnly><ForgotPasswordPage /></GuestOnly>} />
            <Route path="/reset-password" element={<GuestOnly><ResetPasswordPage /></GuestOnly>} />
            <Route path="/verify-email" element={<VerifyEmailPage />} />

            <Route element={<RequireAuth><Layout /></RequireAuth>}>
              <Route index element={<DashboardPage />} />
              <Route path="onboarding" element={<OnboardingPage />} />
              <Route path="groups" element={<GroupsPage />} />
              <Route path="groups/:groupId" element={<GroupPage />} />
              <Route path="requests" element={<RequestsPage />} />
              <Route path="calendar" element={<CalendarPage />} />
              <Route path="trips" element={<TripsPage />} />
              <Route path="trips/*" element={<Navigate to="/trips" replace />} />
              <Route path="currency" element={<CurrencyPage />} />
              <Route path="analytics" element={<AnalyticsPage />} />
              <Route path="notifications" element={<NotificationsPage />} />
              <Route path="profile" element={<ProfilePage />} />
              <Route path="help" element={<HelpPage />} />
              <Route path="*" element={<NotFoundPage />} />
            </Route>
          </Routes>
        </BrowserRouter>
      </RatesProvider>
    </AppProvider>
  );
}
