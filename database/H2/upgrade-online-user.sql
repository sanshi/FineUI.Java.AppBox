-- 备份并停止所有应用实例，连接已有的 AppBox H2 数据库执行。
-- 同一用户只保留最后活跃的记录。未记录活动时间时按登录时间，时间相同时保留较大的 ID。
DELETE FROM onlines
WHERE id IN (
    SELECT id FROM (
        SELECT id, ROW_NUMBER() OVER (
            PARTITION BY user_id
            ORDER BY COALESCE(update_time, login_time) DESC, id DESC
        ) AS rn
        FROM onlines
    ) AS ranked
    WHERE rn > 1
);

ALTER TABLE onlines ADD CONSTRAINT IF NOT EXISTS uk_onlines_user_id UNIQUE (user_id);
