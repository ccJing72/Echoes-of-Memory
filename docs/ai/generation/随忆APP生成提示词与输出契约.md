# 随忆 APP 生成提示词与输出契约

## 1. 系统提示词原则

AI 生成必须遵守以下原则：

- 只基于输入材料写作。
- 不编造用户未发生的事实。
- 不扩写敏感身份、精确位置、联系方式等隐私信息。
- 输出必须是结构化 JSON，便于服务端校验。
- 文风服从用户选择的风格，但不能牺牲事实准确性。

## 2. 输入结构

```json
{
  "taskId": "uuid",
  "style": "fresh",
  "dateRange": {
    "startDate": "2026-06-01",
    "endDate": "2026-06-01"
  },
  "textRecords": [
    {
      "occurredAt": "2026-06-01T20:00:00+08:00",
      "text": "今天和朋友散步，傍晚的风很舒服。"
    }
  ],
  "voiceTranscripts": [
    {
      "occurredAt": "2026-06-01T21:00:00+08:00",
      "transcript": "晚上回家路上买了花。"
    }
  ],
  "photoSummaries": [
    {
      "fileId": "uuid",
      "takenAt": "2026-06-01T19:30:00+08:00",
      "summary": "一束浅色花放在桌面上。"
    }
  ],
  "locations": [
    {
      "name": "公园",
      "address": "用户确认公开前不得暴露精确地址"
    }
  ]
}
```

## 3. 输出结构

```json
{
  "title": "傍晚散步和一束花",
  "summary": "这一天被散步、晚风和回家路上的花轻轻记住。",
  "content": [
    {
      "type": "paragraph",
      "text": "傍晚的时候，你和朋友一起散步，风很舒服。"
    },
    {
      "type": "paragraph",
      "text": "回家路上买下的一束浅色花，也给这一天留下了温柔的收尾。"
    }
  ],
  "timeline": [
    {
      "timeLabel": "傍晚",
      "text": "和朋友散步。"
    },
    {
      "timeLabel": "晚上",
      "text": "回家路上买了花。"
    }
  ],
  "locationSummary": "这段回忆与用户确认使用的地点有关。",
  "recommendedCoverFileId": "uuid",
  "representativeFileIds": ["uuid"],
  "safetyNotes": []
}
```

## 4. 输出校验规则

| 字段 | 校验 |
|---|---|
| `title` | 非空，长度 4 到 40 个中文字符。 |
| `summary` | 非空，长度不超过 100 个中文字符。 |
| `content` | 至少 1 个段落，最多 8 个段落。 |
| `timeline` | 可为空，若存在则每项必须有 `timeLabel` 和 `text`。 |
| `recommendedCoverFileId` | 必须来自输入照片 ID。 |
| `representativeFileIds` | 必须来自输入照片 ID。 |
| `safetyNotes` | 仅服务端留存，不展示给普通用户。 |

## 5. 风格说明

| 风格 | 说明 |
|---|---|
| 简洁 | 句子短，信息明确，适合日记式记录。 |
| 清新 | 语气轻柔，适度使用画面感。 |
| 动漫 | 更有情绪和场景感，但不能夸张编造。 |
| 治愈 | 温和、安定，避免过度鸡汤。 |

## 6. 禁止输出

- 编造新的同行人、地点、活动。
- 暴露完整手机号、精确地址、身份证号、账号标识。
- 生成引导用户付费、投资、治疗、诊断的内容。
- 生成歧视、色情、暴力、自伤鼓励等内容。
