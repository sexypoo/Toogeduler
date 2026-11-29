import { test } from "node:test";
import assert from "node:assert/strict";
import { availabilityDraft, eventRequestBody } from "./event-source.ts";

const GROUP = { id: 3, name: "독서 모임", color: "#19b7b1" };
const SLOT = { startAt: "2026-12-05T19:00:00+09:00", endAt: "2026-12-05T21:00:00+09:00" };
const times = (d: { startAt?: string; endAt?: string }) => ({ startAt: d.startAt!, endAt: d.endAt! });

test("'함께 되는 시간'에서 연 초안을 저장하면 본문에 fromAvailability: true 가 실린다", () => {
  const draft = availabilityDraft(GROUP, SLOT);
  const body = eventRequestBody(draft, times(draft));
  assert.equal(body.fromAvailability, true);
  assert.deepEqual(body.groupIds, [3]);
  assert.equal(draft.color, "#19B7B1");
});

test("모달에서 시간을 바꿔도 출처는 유지된다", () => {
  const edited = { ...availabilityDraft(GROUP, SLOT), startAt: "2026-12-05T20:00:00+09:00" };
  const body = eventRequestBody(edited, times(edited));
  assert.equal(body.fromAvailability, true);
  assert.equal(body.startAt, "2026-12-05T20:00:00+09:00");
});

test("직접 만든 새 일정은 fromAvailability: false 로 보낸다", () => {
  const draft = { title: "점심", ...SLOT, visibilities: ["GROUP" as const], groupIds: [3] };
  assert.equal(eventRequestBody(draft, times(draft)).fromAvailability, false);
});

test("기존 일정 수정 본문에는 출처를 싣지 않는다", () => {
  const existing = { ...availabilityDraft(GROUP, SLOT), id: 9 };
  assert.equal("fromAvailability" in eventRequestBody(existing, times(existing)), false);
});
