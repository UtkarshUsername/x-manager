import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import ts from 'typescript';

const source = readFileSync(new URL('../src/follow-log/use-follow-log.ts', import.meta.url), 'utf8');
const { outputText } = ts.transpileModule(source, {
  compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
});

test('removes a deleted bookmark even when the list cannot reload', async () => {
  const deleted = { id: '9007199254740992', handle: 'Deleted', url: 'https://x.com/Deleted/status/9007199254740992', savedAt: 1000 };
  const kept = { id: '9007199254740993', handle: 'Kept', url: 'https://x.com/Kept/status/9007199254740993', savedAt: 2000 };
  let storedPosts = [kept, deleted];
  let changed;
  const native = {
    addListener(_event, listener) {
      changed = listener;
      return { remove() {} };
    },
    async listPosts() {
      if (storedPosts.length === 1) throw new Error('List unavailable');
      return storedPosts;
    },
    async removePost(id) {
      storedPosts = storedPosts.filter((post) => post.id !== id);
      changed();
    },
  };

  let state;
  let mountEffect;
  const ref = { current: 0 };
  const imports = {
    expo: { requireOptionalNativeModule: () => native },
    react: {
      useState(initial) {
        state ??= initial;
        return [state, (update) => { state = typeof update === 'function' ? update(state) : update; }];
      },
      useRef: () => ref,
      useCallback: (callback) => callback,
      useEffect: (effect) => { mountEffect ??= effect; },
    },
    'react-native': { AppState: { addEventListener: () => ({ remove() {} }) } },
  };
  const exports = {};
  new Function('require', 'exports', outputText)((name) => imports[name], exports);
  const { useFollowLog } = exports;
  useFollowLog();
  const unmount = mountEffect();
  try {
    await Promise.resolve();
    assert.deepEqual(useFollowLog().posts, [kept, deleted]);

    await useFollowLog().removePost(deleted.id);

    assert.equal(useFollowLog().loadError, true);
    assert.deepEqual(useFollowLog().posts, [kept]);
  } finally {
    unmount();
  }
});
