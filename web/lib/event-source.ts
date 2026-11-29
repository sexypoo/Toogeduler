// "함께 되는 시간"에서 고른 시간을 일정 초안으로 열고, 저장 요청 본문을 만드는 순수 로직. 화면 없이 테스트할 수 있게 컴포넌트와 나눠 둡니다.
import { EVENT_COLORS } from "./colors.ts";
import type { CalendarEvent, Group, Slot } from "./types.ts";

/** 그룹 공개 일정 초안. fromAvailability 는 운영 주간 지표(확정된 그룹 일정 수)용이고, 모달에서 시간을 바꿔도 그대로 둡니다. */
export function availabilityDraft(
  group: Pick<Group, "id" | "name" | "color">,
  slot: Pick<Slot, "startAt" | "endAt">,
): Partial<CalendarEvent> {
  const color = group.color.toUpperCase();
  return {
    title: `${group.name} 모임`,
    startAt: slot.startAt,
    endAt: slot.endAt,
    allDay: false,
    visibility: "GROUP",
    visibilities: ["GROUP"],
    reminderMinutes: 30,
    color: EVENT_COLORS.includes(color) ? color : EVENT_COLORS[0],
    groupIds: [group.id],
    announce: true,
    fromAvailability: true,
  };
}

/** 출처는 만들 때(POST)만 보냅니다. 서버도 수정에서는 무시하지만, 기존 일정 수정 본문에는 아예 싣지 않습니다. */
export function eventRequestBody(
  input: Partial<CalendarEvent>,
  times: { startAt: string; endAt: string },
): Partial<CalendarEvent> & { startAt: string; endAt: string; groupIds: number[] } {
  const { fromAvailability, ...rest } = input;
  const body = { ...rest, ...times, groupIds: input.groupIds || [] };
  return input.id ? body : { ...body, fromAvailability: fromAvailability === true };
}
