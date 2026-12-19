-- 일정 출처 (#117). "함께 되는 시간"에서 고른 시간으로 만든 일정이면 true. 기존 일정은 출처를 알 수 없어 false로 둔다.
alter table calendar_events add column from_availability boolean not null default false;
