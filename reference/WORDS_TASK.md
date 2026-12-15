# 할 일: 영어 앱 '잉글리시 카페'의 날마다 단어 목록(JSON) 쓰기

모든 설명·보고는 한국어. 단어·예문은 영어.

## 무엇을
- 읽을 파일: `app/src/main/assets/content/stageN.json` (N은 맡은 단계). 30일치 하루 묶음이 있다. 각 날의 대화(dialogue.lines[].en)와 짧은 읽기(reading.bodyEn)를 읽는다.
- 쓸 파일: `app/src/main/assets/content/words_stageN.json` **새 파일 하나만**. stageN.json을 포함해 다른 파일은 절대 고치지 않는다.
- 날마다 그날 대화·읽기에 실제로 나온 단어 중 학습할 가치가 있는 것을 고른다. 1단계는 8개, 2~5단계는 10개.
  - 그날 핵심 표현(expressions, extraExpressions)에 이미 들어 있는 덩어리를 그대로 되풀이하지 말고, 낱말(또는 짧은 구동사·복합어: "figure out", "trade-off")을 고른다.
  - 너무 쉬운 말(the, go, good 등)은 빼고, 그 단계 학습자가 회화에서 쓸 만한 말. 단계가 오를수록 시사·의견에 쓰는 어휘(sustainable, incentive, trade-off, polarize …).
  - 단계 안에서 같은 단어를 두 번 고르지 않는다.

## 형식
```json
{"stage": N, "days": [
  {"dayId": "sN_dXX", "words": [
    {"id": "sN_dXX_w1", "english": "resilience", "ipa": "/rɪˈzɪliəns/", "pos": "명사",
     "meaningKo": "회복력, 버티는 힘",
     "formInText": "resilience",
     "exampleEn": "Spending upfront on resilience pays off in the long run.",
     "exampleKo": "미리 회복력에 투자하면 길게 보면 이득이에요.",
     "source": "dialogue",
     "collocations": ["build resilience", "climate resilience"],
     "tipKo": "re-SIL-ience, 둘째 음절에 힘. '리질리언스'처럼 말해요."}
  ]}
]}
```
- dayId는 stageN.json의 그날 id와 같게(30일 모두, 순서대로).
- english: 사전형(기본형). formInText: 예문에 실제로 쓰인 모양(예: english "pay off" / formInText "pays off").
- exampleEn: **그날 대화의 한 줄 en 또는 읽기 본문의 한 문장을 글자 그대로** 옮긴다(앞뒤 공백 말고는 바꾸지 않기). formInText가 그 안에 들어 있어야 한다.
- source: 대화에서 왔으면 "dialogue", 읽기에서 왔으면 "reading".
- pos(품사)는 한국어: 명사, 동사, 형용사, 부사, 구동사, 전치사 등.
- meaningKo는 그 문장에서의 뜻 중심, 짧게. collocations 1~3개. tipKo는 발음이나 쓰임 한 줄(한국 사람이 헷갈리는 점).

## 끝나면
- `node reference/check_words.js app/src/main/assets/content/words_stageN.json` 이 오류 0개가 될 때까지 고친다.
- gradle은 돌리지 않는다(다른 작업이 동시에 돌고 있음). git 원격 저장소에 올리지 않는다.
