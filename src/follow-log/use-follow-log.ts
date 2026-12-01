import { requireOptionalNativeModule, type EventSubscription } from 'expo';
import { useCallback, useEffect, useRef, useState } from 'react';
import { AppState } from 'react-native';

export type SavedPost = {
  id: string;
  handle: string;
  url: string;
  savedAt: number;
};

const followLog = requireOptionalNativeModule<{
  listPosts(): Promise<SavedPost[]>;
  removePost(id: string): Promise<void>;
  addListener(event: 'onPostsChanged', listener: () => void): EventSubscription;
}>('XManagerFollowLog');

export function useFollowLog() {
  const [load, setLoad] = useState<{ posts: SavedPost[]; status: 'loading' | 'ready' | 'error' }>({
    posts: [],
    status: 'loading',
  });
  const latest = useRef(0);

  const refresh = useCallback(async () => {
    const request = ++latest.current;
    try {
      const saved = (await followLog?.listPosts()) ?? [];
      if (request !== latest.current) return;
      setLoad({ posts: saved, status: 'ready' });
    } catch {
      if (request === latest.current) setLoad((current) => ({ ...current, status: 'error' }));
    }
  }, []);

  useEffect(() => {
    const changed = followLog?.addListener('onPostsChanged', () => void refresh());
    const appState = AppState.addEventListener('change', (next) => {
      if (next === 'active') void refresh();
    });
    void refresh();
    return () => {
      latest.current++;
      changed?.remove();
      appState.remove();
    };
  }, [refresh]);

  return {
    posts: load.posts,
    loading: load.status === 'loading',
    loadError: load.status === 'error',
    available: followLog !== null,
    removePost: async (id: string) => {
      if (!followLog) throw new Error('Saved posts are unavailable');
      await followLog.removePost(id);
      setLoad((current) => ({
        ...current,
        posts: current.posts.filter((post) => post.id !== id),
      }));
      void refresh();
    },
    retryLoad: () => {
      setLoad((current) => ({ ...current, status: 'loading' }));
      void refresh();
    },
  };
}
