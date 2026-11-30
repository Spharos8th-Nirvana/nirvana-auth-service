# 저장소 작업 지침

## 기준 문서와 우선순위

- [팀 공통 컨벤션](https://github.com/Spharos8th-Nirvana/nirvana-docs/blob/main/nirvana-conventions/README.md)을 먼저 따르고, 작업 종류에 맞는 문서(백엔드: 04·05·07·08·09·10·11)를 읽습니다. 컨벤션 README의 "AI 에이전트 공통 지침"을 따릅니다.
- 충돌 시 우선순위: 보안·법적 요구사항 → 확정된 요구사항·API 계약·데이터 소유권 → 팀 공통 컨벤션 → 이 문서. 이 문서는 Auth 저장소에 필요한 추가 규칙만 담으며 상위 기준을 완화하지 않습니다.

## 작업 지침

- 작업 전에 [README.md](README.md)와 [CONTRIBUTING.md](CONTRIBUTING.md)를 확인합니다.
- 기능 구현이나 버그 수정 요청을 받으면 해당 레포에서 관련 이슈를 검색합니다. 관련 이슈가 없으면 [조직 공용 이슈 템플릿](https://github.com/Spharos8th-Nirvana/.github/tree/main/.github/ISSUE_TEMPLATE)으로 이슈를 자동 생성합니다. 단순 문서 수정은 이슈 없이 PR로 진행할 수 있습니다.
- 변경 후 관련 빌드와 테스트를 실행하고, 실행 여부와 결과를 기록합니다.

## Auth API 응답·예외 처리

- 응답 형식과 예외 처리는 팀 컨벤션 05 §5.3, 07 §7.2와 명세 '에러 코드' 시트를 따릅니다.
- 업무 오류는 서비스에서 `BusinessException(ErrorCode)`로 던지고, 오류 응답은 `GlobalExceptionHandler`가 만듭니다. 오류마다 Exception 클래스를 새로 만들지 않습니다.
- 공통 코드(`VALIDATION_FAILED`, `INVALID_REQUEST`, `UNAUTHORIZED`, `FORBIDDEN`, `NOT_FOUND`, `METHOD_NOT_ALLOWED`, `SERVICE_UNAVAILABLE`, `INTERNAL_SERVER_ERROR`)는 다른 서비스와 같은 이름·의미로 씁니다. Auth 업무 코드는 명세 에러 코드 시트 B의 이름을 씁니다.
- 기존 오류 응답의 HTTP 상태나 공개 코드를 바꾸는 변경은 Breaking Change로 보고, PR에 영향 받는 곳(Frontend, Gateway, 다른 서비스)을 적습니다.
