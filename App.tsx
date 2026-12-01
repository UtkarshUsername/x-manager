import { useCallback, useState } from 'react';
import { StatusBar, StyleSheet } from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { color } from './src/colors';
import { FollowLogScreen } from './src/follow-log/FollowLogScreen';
import { ScrollTimerScreen } from './src/scroll-timer/ScrollTimerScreen';

export default function App() {
  const [showTimer, setShowTimer] = useState(false);
  const closeTimer = useCallback(() => setShowTimer(false), []);

  return (
    <SafeAreaProvider>
      <SafeAreaView style={styles.screen}>
        <StatusBar barStyle="dark-content" />
        <FollowLogScreen visible={!showTimer} onShowTimer={() => setShowTimer(true)} />
        {showTimer && <ScrollTimerScreen onBack={closeTimer} />}
      </SafeAreaView>
    </SafeAreaProvider>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: color.paper },
});
