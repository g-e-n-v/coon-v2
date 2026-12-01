import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";

export type HuTheme = "day" | "night";
export type HuThemeMode = "light" | "dark" | "auto";

const MODE_ORDER: HuThemeMode[] = ["light", "dark", "auto"];
const SYSTEM_DARK_QUERY = "(prefers-color-scheme: dark)";

type HuThemeContextValue = {
  theme: HuTheme;
  mode: HuThemeMode;
  cycleMode: () => void;
};

const HuThemeContext = createContext<HuThemeContextValue>({
  theme: "day",
  mode: "light",
  cycleMode: () => {},
});

export function HuThemeProvider({ children }: { children: ReactNode }) {
  const [mode, setMode] = useState<HuThemeMode>("light");
  const [systemNight, setSystemNight] = useState(
    () => window.matchMedia(SYSTEM_DARK_QUERY).matches,
  );

  useEffect(() => {
    const query = window.matchMedia(SYSTEM_DARK_QUERY);
    const onChange = (event: MediaQueryListEvent) => setSystemNight(event.matches);
    query.addEventListener("change", onChange);
    return () => query.removeEventListener("change", onChange);
  }, []);

  const theme: HuTheme =
    mode === "auto" ? (systemNight ? "night" : "day") : mode === "dark" ? "night" : "day";
  const cycleMode = useCallback(() => {
    setMode((prev) => MODE_ORDER[(MODE_ORDER.indexOf(prev) + 1) % MODE_ORDER.length]);
  }, []);

  const value = useMemo(() => ({ theme, mode, cycleMode }), [theme, mode, cycleMode]);
  return <HuThemeContext.Provider value={value}>{children}</HuThemeContext.Provider>;
}

export function useHuTheme() {
  return useContext(HuThemeContext);
}
