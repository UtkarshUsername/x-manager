import { requireOptionalNativeModule } from 'expo';
import { useEffect, useRef, useState } from 'react';
import { AppState, Linking } from 'react-native';

export type TimerState = {
  enabled: boolean;
  granted: boolean;
  running: boolean;
  locked: boolean;
  foregroundMode: boolean;
  elapsed: string;
  sawScrollEvents: boolean;
  overlayFailed: boolean;
};

const timer = requireOptionalNativeModule<{
  getState(): Promise<TimerState>;
  setEnabled(enabled: boolean): Promise<TimerState>;
  setForegroundMode(foreground: boolean): Promise<TimerState>;
}>('XManagerScrollTimer');

export function useScrollTimer() {
  const [state, setState] = useState<TimerState>();
  const [busy, setBusy] = useState(false);
  const [readFailed, setReadFailed] = useState(false);
  const [actionError, setActionError] = useState('');
  const writing = useRef(false);
  const revision = useRef(0);

  useEffect(() => {
    if (!timer) return;
    const native = timer;

    async function refresh() {
      if (writing.current) return;
      const request = ++revision.current;
      try {
        const snapshot = await native.getState();
        if (request !== revision.current) return;
        setState(snapshot);
        setReadFailed(false);
      } catch {
        if (request === revision.current) setReadFailed(true);
      }
    }

    void refresh();
    const subscription = AppState.addEventListener('change', (next) => {
      if (next === 'active') void refresh();
    });
    // Android can connect the service after the settings screen regains focus.
    const poll = setInterval(() => {
      if (AppState.currentState === 'active') void refresh();
    }, 2_000);
    return () => {
      revision.current++;
      clearInterval(poll);
      subscription.remove();
    };
  }, []);

  async function update(change: () => Promise<TimerState>) {
    if (writing.current) return;
    writing.current = true;
    const request = ++revision.current;
    setBusy(true);
    setActionError('');
    try {
      const snapshot = await change();
      if (request !== revision.current) return;
      setState(snapshot);
      setReadFailed(false);
    } catch {
      if (request === revision.current) setActionError('Could not update the scroll timer settings.');
    } finally {
      writing.current = false;
      if (request === revision.current) setBusy(false);
    }
  }

  return {
    available: timer !== null,
    state,
    busy,
    error: actionError || (readFailed ? 'Could not read the scroll timer settings.' : ''),
    openAccessibility: async () => {
      setActionError('');
      try {
        await Linking.sendIntent('android.settings.ACCESSIBILITY_SETTINGS');
      } catch {
        setActionError('Open Android Settings and look for Accessibility.');
      }
    },
    setEnabled: async (enabled: boolean) => {
      if (timer) await update(() => timer.setEnabled(enabled));
    },
    setForegroundMode: async (foreground: boolean) => {
      if (timer) await update(() => timer.setForegroundMode(foreground));
    },
  };
}
