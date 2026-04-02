import { useState, useEffect, useCallback, createContext, useContext } from 'react';
import { CheckCircle2, AlertTriangle, XCircle, X } from 'lucide-react';

type ToastSeverity = 'success' | 'warning' | 'error';

interface Toast {
  id: number;
  severity: ToastSeverity;
  message: string;
  detail?: string;
}

interface ToastContextValue {
  toast: (severity: ToastSeverity, message: string, detail?: string) => void;
}

const ToastContext = createContext<ToastContextValue>({ toast: () => {} });

export const useToast = () => useContext(ToastContext);

let nextId = 0;

export function ToastProvider({ children }: { children: React.ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([]);

  const addToast = useCallback((severity: ToastSeverity, message: string, detail?: string) => {
    const id = ++nextId;
    setToasts((prev) => [...prev, { id, severity, message, detail }]);
    // Haptic feedback via Vibration API (mobile devices)
    if (navigator.vibrate) {
      switch (severity) {
        case 'success': navigator.vibrate(50); break;
        case 'warning': navigator.vibrate([50, 30, 50]); break;
        case 'error':   navigator.vibrate([80, 40, 80, 40, 80]); break;
      }
    }
  }, []);

  const removeToast = useCallback((id: number) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  return (
    <ToastContext.Provider value={{ toast: addToast }}>
      {children}
      <div className="fixed top-4 right-4 z-50 flex flex-col gap-2 w-96 max-w-[calc(100vw-2rem)]">
        {toasts.map((t) => (
          <ToastItem key={t.id} toast={t} onDismiss={removeToast} />
        ))}
      </div>
    </ToastContext.Provider>
  );
}

const SEVERITY_STYLES: Record<ToastSeverity, string> = {
  success: 'bg-emerald-50 text-emerald-800 border-emerald-200 dark:bg-emerald-900/80 dark:text-emerald-200 dark:border-emerald-700',
  warning: 'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-900/80 dark:text-amber-200 dark:border-amber-700',
  error: 'bg-red-50 text-red-800 border-red-200 dark:bg-red-900/80 dark:text-red-200 dark:border-red-700',
};

const SEVERITY_ICONS: Record<ToastSeverity, React.ReactNode> = {
  success: <CheckCircle2 size={18} className="shrink-0 mt-0.5" />,
  warning: <AlertTriangle size={18} className="shrink-0 mt-0.5" />,
  error: <XCircle size={18} className="shrink-0 mt-0.5" />,
};

const AUTO_DISMISS_MS: Record<ToastSeverity, number> = {
  success: 4000,
  warning: 6000,
  error: 8000,
};

function ToastItem({ toast, onDismiss }: { toast: Toast; onDismiss: (id: number) => void }) {
  const [exiting, setExiting] = useState(false);

  useEffect(() => {
    const timer = setTimeout(() => setExiting(true), AUTO_DISMISS_MS[toast.severity]);
    return () => clearTimeout(timer);
  }, [toast.severity]);

  useEffect(() => {
    if (!exiting) return;
    const timer = setTimeout(() => onDismiss(toast.id), 300);
    return () => clearTimeout(timer);
  }, [exiting, toast.id, onDismiss]);

  return (
    <div
      className={`flex items-start gap-3 p-4 rounded-lg border shadow-lg text-sm backdrop-blur-sm transition-all duration-300 ${
        SEVERITY_STYLES[toast.severity]
      } ${exiting ? 'opacity-0 translate-x-4' : 'opacity-100 translate-x-0 animate-slide-in'}`}
    >
      {SEVERITY_ICONS[toast.severity]}
      <div className="flex-1 min-w-0">
        <p className="font-medium">{toast.message}</p>
        {toast.detail && <p className="mt-1 text-xs opacity-80">{toast.detail}</p>}
      </div>
      <button
        onClick={() => setExiting(true)}
        className="shrink-0 opacity-60 hover:opacity-100 transition-opacity"
      >
        <X size={16} />
      </button>
    </div>
  );
}
