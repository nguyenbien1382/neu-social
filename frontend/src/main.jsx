import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { CssBaseline, ThemeProvider } from '@mui/material';
import theme from './theme';
import App from './App.jsx';
import { AuthProvider } from './context/AuthContext';
import { RealtimeProvider } from './realtime/RealtimeProvider';

// Don't retry 4xx errors (404, 403...): they won't succeed on a second try
const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // Data is fresh for 30 s: going back to a page or refocusing the tab shows it instantly instead of
      // refetching every list on screen. Changes still appear at once, because every mutation and every
      // realtime event invalidates the queries it affects.
      staleTime: 30_000,
      retry: (failureCount, error) => {
        const status = error?.response?.status;
        return !(status >= 400 && status < 500) && failureCount < 3;
      },
    },
  },
});

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <ThemeProvider theme={theme}>
        <CssBaseline />
        <BrowserRouter>
          <AuthProvider>
            <RealtimeProvider>
              <App />
            </RealtimeProvider>
          </AuthProvider>
        </BrowserRouter>
      </ThemeProvider>
    </QueryClientProvider>
  </StrictMode>
);