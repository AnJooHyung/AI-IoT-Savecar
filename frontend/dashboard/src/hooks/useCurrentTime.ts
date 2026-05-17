import { useEffect, useState } from "react";

const formatCurrentTime = () =>
  new Intl.DateTimeFormat("ko-KR", {
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
    hour12: false,
  }).format(new Date());

export const useCurrentTime = () => {
  const [currentTime, setCurrentTime] = useState<string>(formatCurrentTime);

  useEffect(() => {
    const timer = window.setInterval(() => {
      setCurrentTime(formatCurrentTime());
    }, 1000);

    return () => window.clearInterval(timer);
  }, []);

  return currentTime;
};
