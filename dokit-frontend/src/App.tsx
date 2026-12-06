import React, { useEffect, useState } from 'react';
import { AuthPage } from './components/AuthPage';
import { DashboardPage } from './components/DashboardPage';
import { authApi, tokenStorage } from './services/api';
import type { UserResponse } from './types/api';

export const App: React.FC = () => {
  const [user, setUser] = useState<UserResponse | null>(() => tokenStorage.getUser());
  const [checking, setChecking] = useState<boolean>(() => Boolean(tokenStorage.getAccessToken()));

  useEffect(() => {
    const onUnauthorized = () => setUser(null);
    window.addEventListener('dokit:unauthorized', onUnauthorized);

    if (tokenStorage.getAccessToken()) {
      authApi
        .me()
        .then((u) => {
          setUser(u);
          localStorage.setItem('dokit_user', JSON.stringify(u));
        })
        .catch(() => {
          tokenStorage.clear();
          setUser(null);
        })
        .finally(() => setChecking(false));
    } else {
      setChecking(false);
    }

    return () => window.removeEventListener('dokit:unauthorized', onUnauthorized);
  }, []);

  if (checking) {
    return (
      <div className="boot-screen">
        <div className="spinner-lg" />
        <p>Connecting to DOKit Platform...</p>
      </div>
    );
  }

  if (!user) {
    return <AuthPage onAuthenticated={setUser} />;
  }

  return <DashboardPage user={user} onLogout={() => setUser(null)} />;
};

export default App;
