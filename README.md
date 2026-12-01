### 2026-12-01 GitHub Push
#### 본 어플리케이션을 개발하기 위한 기본 작업 환경과 코드 프레임
## 작업 환경 설정
- 개발 환경(Code Editer) Android Studio 사용 <br>
- MyApplication 기본 양식대로 Project 생성
- Github 와 연동 및 git 활용을 위하여 git Download
  Android Studio는 기본적으로 Git과 GitHub가 Plugins 되어있음
- 코드 결과물 확인은 Clean and Assemble Project with Tests로 빌드하여 확인중
<br>이미지참고 부탁드립니다.<br>
<img width="780" height="407" alt="AndroidBuild" src="https://github.com/user-attachments/assets/f81ac910-cce5-4a01-bc8c-39284b92b903" />
<br>
- APK 파일 경로: 사용자디렉토리\AndroidStudioProjects\MyApplication\app\build\outputs\apk\debug\app-debug.apk


## Ver 1.0 / 캐시비·티머니 테스트 카드
<br>
폰을 테스트 카드로 내세워 리더가 MCU에 보내는 13바이트 줄을 캐시비 `43` 또는 티머니 `54`로 맞추며, 화면의 예상 데이터는 표시용.

### AndroidManifest(xml)
```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="kr.ntmore.cardtest"
    android:versionCode="1"
    android:versionName="1.0">
```

### Accounts(java)
```java
public static int role(String id, String password) {
    if (!"ntmore".equals(id)) {
        return NONE;
    }
    if ("ntmore09!@#".equals(password)) {
        return ADMIN;
    }
    if ("ntmore09".equals(password)) {
        return USER;
    }
    return NONE;
}
```

### CardStore(java)
```java
private static final byte[] DEFAULT_NUMBER = new byte[] {
        0x10, 0x40, 0x12, (byte) 0x99, 0x17, 0x57, 0x25, 0x10
};
private static volatile boolean responding = true;
private static volatile int typeByte = 0x43;

responding = pref.getBoolean("responding", true);
int storedType = pref.getInt(typeKey(account), 0x43);
typeByte = storedType == 0x54 ? 0x54 : 0x43;
```

### CardProfile(java)
```java
public static byte[] hostFrame(byte[] cardNumber) {
    byte[] frame = new byte[13];
    frame[0] = 0x02;
    frame[1] = 0x00;
    frame[2] = 0x09;
    frame[3] = (byte) CardStore.typeByte();
    System.arraycopy(cardNumber, 0, frame, 4, 8);
    int lrc = 0;
    for (int i = 1; i <= 11; i++) {
        lrc ^= frame[i] & 0xFF;
    }
    frame[12] = (byte) lrc;
    return frame;
}
```

### Responses(java)
```java
if (!CardStore.responding()) {
    return NOT_FOUND.clone();
}
if (p1 == 0x04 && Hex.same(data, CASHBEE_AID)) {
    return CardStore.cashbee() ? purse() : NOT_FOUND.clone();
}
if (p1 == 0x04 && Hex.same(data, TMONEY_AID)) {
    return CardStore.cashbee() ? NOT_FOUND.clone() : purse();
}
```

### MainActivity(java)
```java
int adminOnly = role == Accounts.ADMIN ? View.VISIBLE : View.GONE;
expectedBlock.setVisibility(adminOnly);
tagBlock.setVisibility(adminOnly);

private void showExpected() {
    if (!CardStore.responding()) {
        expected.setTextColor(0xFF757575);
        expected.setText("응답이 꺼져 있습니다.");
        return;
    }
    expected.setTextColor(0xFF1565C0);
    expected.setText(Hex.format(CardProfile.hostFrame(cardNumber)));
}

type43.setTextColor(cashbee ? 0xFF1565C0 : 0xFF9E9E9E);
type54.setTextColor(cashbee ? 0xFF9E9E9E : 0xFF1565C0);
enableAid.setTextColor(on ? 0xFF1B8A3E : 0xFF9E9E9E);
resetAid.setTextColor(on ? 0xFF9E9E9E : 0xFFD32F2F);
```

<br>

### 진행 내용
**Ver 1.0**
1. 처음 설치하거나 앱 데이터를 지운 뒤 기본값은 `43` 캐시비, 응답 켜기, 카드번호 `1040 1299 1757 2510`
2. 종류는 관리자와 사용자 계정마다 따로 저장. 응답 켜기/끄기와 카드번호는 계정이 달라도 한 값을 같이 씀
3. 아이디는 `ntmore`. 관리자 비밀번호 `ntmore09!@#`는 예상 데이터와 실물 카드 로그까지 표시. 사용자 비밀번호 `ntmore09`는 카드번호, 종류, 응답 켜기/끄기만 표시
4. 비밀번호로 한 번 로그인하면 다음부터 그 계정을 지문으로 열 수 있음. 계정을 바꿀 때는 비밀번호를 사용
5. 카드번호는 HEX 16자리. 화면에는 `1111 2222 3333 4444`처럼 네 자리씩 띄어 표시
6. 선택된 종류 버튼은 파란색, 선택되지 않은 종류 버튼은 회색
7. 응답이 켜져 있으면 `응답 켜기`가 녹색이고 `응답 끄기`는 회색. 꺼져 있으면 `응답 끄기`가 빨간색이고 `응답 켜기`는 회색
8. `리더기 태그 시 출력 예상되는 데이터`는 응답이 켜져 있고 번호가 8바이트일 때만 파란색. 꺼져 있으면 회색으로 `응답이 꺼져 있습니다.`만 표시
<br>관라자 계정 기준 출력 메인 화면입니다.<br>
<img width="648" height="1404" alt="cardtest1" src="https://github.com/user-attachments/assets/53073a44-57eb-4d52-9599-0d73584d7790" />
<br>

9. 예상 줄은 `02 00 09` + 타입 1바이트 + 카드번호 8바이트 + LRC. LRC는 길이부터 카드번호까지 XOR. 기본 캐시비 번호는 `02 00 09 43 10 40 12 99 17 57 25 10 E4`
10. 캐시비 `43`과 티머니 `54`가 리더에서 나오게 된 부분은 AID 응답이다. `43 캐시비`는 캐시비 AID `D4100000140001`만 성공하고 발행사 `0B`, 잔액 명령 `90 5C`. `54 티머니`는 티머니 AID `D4100000030001`만 성공하고 발행사 `08`, 잔액 명령 `90 4C`. 잔액 값은 둘 다 0. 코드는 위 `Responses`의 AID 분기
11. 설정 AID `A0000004520001`은 두 종류 모두 성공하고, 다음 카드 AID와 카드번호를 그 응답에 넣음
12. 응답이 꺼져 있으면 선택 명령은 `6A82`. 이 앱은 번호를 돌려주지 않음
13. 관리자 화면이 앞에 있는 동안 실물 카드를 대면 로그에 적음. 카드 읽기 버튼은 없고, 이 읽기가 리더 응답을 끄지는 않음. 마이페어 섹터 키는 읽지 않음
14. 타입 `50`은 이 버전에 없음. 화면의 13바이트 줄은 리더가 만드는 MCU 표시이고, 앱이 NFC로 그 줄을 보내지 않음
15. 테스트 중 삼성 월렛에 같은 교통카드가 있으면 폰이 고르는 창을 띄울 수 있으므로 월렛 교통카드는 끄고 이 화면을 리더에 댐
<br>
---
