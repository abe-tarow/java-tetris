# Java Tetris

**OpenJDK 21** (표준 Swing/AWT)과 **H2 Embedded DB**로 구현한 테트리스 게임입니다.

## 주요 기능

- **표준 10×20 보드** (+ 상단 2줄 스폰 버퍼)
- **7-Bag 랜덤 생성기** & 다음 블록 3개 미리보기 (`NEXT`)
- **SRS(Super Rotation System) 벽 킥(Wall Kick)** 시계/반시계 회전
- **고스트 블록(Ghost Piece)**: 현재 블록이 착지할 위치 미리보기
- **홀드(Hold) 기능**: 턴당 1회 블록 보관·교체
- **락 딜레이(Lock Delay)**: 바닥 착지 직후 미세 이동·회전 여유 시간 제공
- **100 스테이지 시스템**: 총 100개 스테이지(스테이지당 15줄 클리어 조건), 10종 배경 테마, 스테이지별 낙하 속도·초기 장애물(5스테이지~), 클리어 보너스 및 시작 스테이지 선택(1~100)
- **점수·콤보 시스템**: 스테이지 배율 기반 점수 및 콤보 보너스
- **Embedded DB(H2) 점수 등록 및 명예의 전당(TOP 10)**: 게임 종료 시 플레이어 이름으로 점수를 로컬 파일 DB(`data/tetris_scores.mv.db`)에 영구 저장하고, 최고 점수 자동 연동 및 랭킹 조회(`L`) 지원
- **시작 플레이 데모(AI Attract Mode)**: 게임 최초 실행 시 휴리스틱 AI가 자동으로 플레이를 시연하며, `Enter` / `Space` / `R` 또는 보드 클릭으로 즉시 실제 게임 시작
- **아케이드 효과음(Java Sound 합성)**: 외부 오디오 파일 없이 이동·회전·드롭·홀드·줄 제거·테트리스·스테이지 클리어·게임 오버 효과음 재생 (`M` 키로 음소거 토글)
- **일시정지 및 재시작** 오버레이 UI

## 프로젝트 구조

```text
java-tetris/
├── lib/
│   └── h2-2.3.232.jar          # H2 Embedded DB JDBC 드라이버
├── data/                       # 실행 시 자동 생성되는 로컬 H2 DB 파일
├── src/tetris/
│   ├── TetrisApp.java          # 메인 진입점 (JFrame)
│   ├── GamePanel.java          # Swing 렌더링 및 키보드 입력 처리
│   ├── DemoPlayer.java         # 시작 화면 AI 자동 플레이 데모 컨트롤러
│   ├── StageTheme.java         # 100 스테이지 배경 테마 정의
│   ├── SoundEffects.java       # Java Sound API 기반 아케이드 효과음 합성기
│   ├── ScoreDialog.java        # 점수 등록 및 TOP 10 랭킹 다이얼로그
│   ├── ScoreRepository.java    # H2 Embedded DB 점수 저장·조회 저장소
│   ├── ScoreEntry.java         # 점수 레코드 모델
│   ├── TetrisEngine.java       # 순수 게임 로직 (보드, SRS, 점수, 7-Bag)
│   ├── Piece.java              # 낙하 중인 블록 상태
│   ├── TetrominoType.java      # 7종 테트로미노 모양·회전·색상 정의
│   ├── TetrisEngineTest.java   # 엔진 단위 테스트
│   ├── DemoPlayerTest.java     # 데모 AI 단위 테스트
│   ├── SoundEffectsTest.java   # 효과음 및 이벤트 콜백 단위 테스트
│   └── ScoreRepositoryTest.java# Embedded DB 저장소 단위 테스트
├── run.bat                     # Windows 원클릭 컴파일 & 실행 스크립트
└── README.md
```

## 실행 방법

OpenJDK 21 (Eclipse Temurin 21)이 설치되어 있어야 합니다.

### 1) 터미널(PowerShell / CMD)에서 실행

```powershell
mkdir out -Force
javac --release 21 -encoding UTF-8 -cp "lib/*" -d out src/tetris/*.java
java -cp "out;lib/*" tetris.TetrisApp
```

또는 Windows에서 `run.bat`을 실행하면 자동으로 컴파일 후 게임이 시작됩니다.

### 2) 단위 테스트 실행

```powershell
java -cp "out;lib/*" tetris.TetrisEngineTest
java -cp "out;lib/*" tetris.DemoPlayerTest
java -cp "out;lib/*" tetris.SoundEffectsTest
java -cp "out;lib/*" tetris.ScoreRepositoryTest
```

## 조작법

| 키 | 동작 |
|---|---|
| `←` / `→` (또는 `A` / `D`) | 좌우 이동 |
| `↑` / `X` (또는 `W`) | 시계 방향 회전 |
| `Z` | 반시계 방향 회전 |
| `↓` (또는 `S`) | 소프트 드롭 (+1점/칸) |
| `Space` | 하드 드롭 (+2점/칸) |
| `C` / `Shift` | 홀드 (블록 보관/교체) |
| `L` | 명예의 전당(TOP 10 랭킹) 열기 |
| `M` | 효과음 켜기 / 끄기 (음소거) |
| `N` | (게임 오버 시) 점수 등록 창 열기 |
| `P` / `Esc` | 일시정지 / 재개 |
| `R` | 게임 재시작 |
