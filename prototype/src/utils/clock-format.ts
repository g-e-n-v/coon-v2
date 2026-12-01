import dayjs, { type Dayjs } from "dayjs";
import localizedFormat from "dayjs/plugin/localizedFormat";
import "dayjs/locale/vi";

dayjs.extend(localizedFormat);
dayjs.locale("vi");

const VI_WEEKDAYS = ["Chủ nhật", "Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7"];

export function formatViClock(input: Date | Dayjs) {
  const now = dayjs(input);
  return {
    time: now.format("LT"),
    date: `${VI_WEEKDAYS[now.day()]}│${now.format("L")}`,
  };
}
