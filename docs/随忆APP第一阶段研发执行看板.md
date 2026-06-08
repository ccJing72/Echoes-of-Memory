# 闅忓繂 APP 绗竴闃舵鐮斿彂鎵ц鐪嬫澘

## 1. 鎵ц鍙ｅ緞

鏈枃妗ｇ敤浜庢妸 `闅忓繂APP绗竴闃舵鐮斿彂浠诲姟鎷嗚В.md` 涓殑绗竴闃舵浠诲姟鍒嗛厤缁欎唬鐞嗗洟闃燂紝骞朵綔涓虹爺鍙戞墽琛屾湡闂寸殑鐘舵€佺湅鏉裤€傚綋鍓嶆墽琛岀瓥鐣ヤ负鍏堝畬鎴?**M2 鎶€鏈簳搴?*锛屽啀鍚?M3 MVP 闂幆婊氬姩鎺ㄨ繘銆?
褰撳墠鎶€鏈彛寰勪繚鎸佷负锛?
```text
Flutter + Spring Boot API + Spring Boot Worker + Next.js + PostgreSQL + Redis Stream + 鍥藉唴瀵硅薄瀛樺偍
```

绗竴闃舵鐮斿彂缁堟€佷粛浠?M5 涓哄噯锛屼絾褰撳墠棣栨壒鍙獙璇佷氦浠樿仛鐒︼細

- 宸ョ▼鐩綍鍜屾湰鍦板紑鍙戝熀纭€璁炬柦銆?- PostgreSQL 鍒濆杩佺Щ銆?- Spring Boot API 鍜?Worker 楠ㄦ灦銆?- Next.js 鍏紑鍒嗕韩椤靛拰鍚庡彴璺敱楠ㄦ灦銆?- Flutter 瀹㈡埛绔伐绋嬬粨鏋勫拰鏍稿績妯″潡鍗犱綅銆?- 鍚堣銆佸畨鍏ㄣ€佹祴璇曘€佽繍缁寸殑绗竴鎵瑰彲鎵ц娓呭崟銆?
## 2. 浠ｇ悊鍒嗗伐鎬昏

| 浠ｇ悊 | 璐熻矗鑼冨洿 | 棣栨壒浠诲姟 | 涓昏鍐欏叆鑼冨洿 | 褰撳墠鐘舵€?|
|---|---|---|---|---|
| Senior Project Manager | 鐮斿彂鑺傚銆佷换鍔′緷璧栥€侀噷绋嬬妫€鏌?| 缁存姢鏈湅鏉匡紝璺熻釜 M2/M3/M4/M5 妫€鏌ョ偣 | `docs/` | 棣栫増瀹屾垚 |
| Product Manager | 闇€姹傝寖鍥淬€丳0/P1 浼樺厛绾с€佹寚鏍囧彛寰?| 鏍￠獙绗竴闃舵鑼冨洿锛岃ˉ鍏呴獙鏀跺彛寰?| `docs/product/` | 棣栫増瀹屾垚 |
| UX Architect | 淇℃伅鏋舵瀯銆佹祦绋嬨€侀〉闈㈢粨鏋?| 缁嗗寲鏍稿績闂幆娴佺▼鍜屽紓甯哥姸鎬?| `docs/design/ux/` | 棣栫増瀹屾垚 |
| UI Designer | 瑙嗚绯荤粺銆佺粍浠惰鑼?| 褰㈡垚 App 涓庡垎浜〉璁捐绯荤粺鍒濈 | `docs/design/ui/` | 棣栫増瀹屾垚 |
| Mobile App Builder | Flutter 瀹㈡埛绔?| FL-01銆丗L-02 鐨勫伐绋嬮鏋跺拰鍚姩/鐧诲綍鍩虹 | `apps/mobile/`銆乣docs/dev/` | M3 缃戠粶濂戠害鍗犱綅鍜屽鎴风 13 涓?P0 浠诲姟鎷嗚В瀹屾垚锛屽緟 Flutter SDK 楠岃瘉 |
| Backend Architect | Spring Boot API 涓?Worker | API-01銆乄K-01 鐨勫伐绋嬮鏋跺拰鏈€灏忔帴鍙?| `services/`銆乣docs/dev/` | M3 棣栨壒鎺ュ彛妗┿€侀壌鏉冦€佷笂浼犲畨鍏ㄥ垏鐗囥€佹枃浠?UUID ID銆乣photo -> image` 鏄惧紡鏄犲皠銆佹枃浠朵笅杞?杞垹闄ゃ€佹枃浠?`FileRepository` 浠撳偍杈圭晫銆佹枃浠?`JdbcFileRepository` 棣栦釜钀藉簱鍒囩墖銆佽褰曞唴瀛樻€?CRUD銆佽褰曟枃浠?鍦扮偣缁戝畾銆佽褰曞垪琛ㄥ彂鐢熸椂闂存父鏍囧垎椤点€佽褰?`RecordRepository` 浠撳偍杈圭晫鍜屾樉寮忓啓鍥炲绾︺€佽褰?JDBC SQL 濂戠害銆乣db`/`db-dev` profile銆丣DBC/Flyway/PostgreSQL 渚濊禆銆乣JdbcRecordRepository` 棣栦釜钀藉簱鍒囩墖銆佷綅缃?CRUD銆佷綅缃?`LocationRepository` 浠撳偍杈圭晫銆佷綅缃?`JdbcLocationRepository` 棣栦釜钀藉簱鍒囩墖銆佷綅缃垪琛ㄦ父鏍囧垎椤点€佷綅缃潵婧愭灇涓炬牎楠屻€佸弬鏁扮粦瀹氶敊璇粺涓€ 400銆佺敓鎴愪换鍔¤緭鍏ユ牎楠屽拰鍐呭瓨鎬佷换鍔′粨鍌ㄥ畬鎴愶紱鐢熸垚浠诲姟骞跺彂骞傜瓑鍒涘缓鍜屽凡鍒犻櫎鏂囦欢鎷掔粷鐢熸垚宸茶ˉ鍥炲綊瑕嗙洊锛涚爺鍙戞€佺敤鎴?ID 宸叉敼涓?UUID 鍏煎瀛楃涓诧紝鏈煡 `access_*` 宸叉嫆缁濓紝鐭俊鐧诲綍 token 涓庨壌鏉冪敤鎴峰凡淇濇寔涓€鑷达紝Service 绌?`AuthContext` 宸叉樉寮忔嫆缁濓紱API 153 个测试通过，生成任务数据库仓储切片已完成 |
| Database Optimizer | PostgreSQL 妯″瀷涓庣储寮?| DB-01銆丏B-02銆丏B-03 鍒濆杩佺Щ | `database/`銆乣docs/dev/` | M3 闅愮鍚屾剰銆佸垎浜?token 鍝堝笇銆佺储寮曡ˉ榻愬拰妯″瀷澶嶆牳瀹屾垚锛涜褰曘€佷綅缃拰鏂囦欢鎸佷箙鍖栬矾寰勫凡澶嶆牳锛岀爺鍙戞€?`userId` 宸插榻?PostgreSQL `uuid` 鏍煎紡锛宍fileId` 宸叉敼涓虹函 UUID锛宍photo -> image` 鏄犲皠宸叉樉寮忓寲锛涘凡鏂板 V2 缁勫悎褰掑睘绾︽潫銆乂3 閫氱敤骞傜瓑閿潤鎬佽縼绉诲拰 `db-dev` 鏈湴鐢ㄦ埛绉嶅瓙锛涜褰曟湇鍔″凡鎺ュ叆 `JdbcRecordRepository` 棣栦釜鍒囩墖锛屼綅缃湇鍔″凡鎺ュ叆 `JdbcLocationRepository` 棣栦釜鍒囩墖锛屾枃浠舵湇鍔″凡鎺ュ叆 `JdbcFileRepository` 棣栦釜鍒囩墖锛岀湡瀹炶惤搴撲粛闇€ PostgreSQL/Flyway 瀹炲簱楠岃瘉鍜屾洿澶氫粨鍌ㄩ泦鎴愭祴璇?|
| Frontend Developer | Next.js Web | WEB-01銆佸叕寮€鍒嗕韩椤靛拰鍚庡彴璺敱楠ㄦ灦 | `apps/web/` | 棣栫増瀹屾垚锛屾祴璇曞拰鏋勫缓閫氳繃 |
| AI Engineer | AI 鍥炬枃鐢熸垚閾捐矾 | WK-04 鐨勬彁绀鸿瘝銆佺粨鏋勫寲杈撳嚭鍜屾垚鏈帶鍒惰璁?| `docs/ai/generation/` | 棣栫増瀹屾垚 |
| Voice AI Integration Engineer | 璇煶杞啓閾捐矾 | WK-02 鐨?ASR 鎺ュ彛杈圭晫鍜屽け璐ヤ繚鐣欑瓥鐣?| `docs/ai/voice/` | 棣栫増瀹屾垚 |
| DevOps Automator | 鏈湴鐜銆丆I/CD銆侀儴缃?| OPS-01銆丱PS-02 鐨勫紑鍙戠幆澧冨拰 CI 鍒濈増 | `.github/`銆乣deploy/`銆乣scripts/` | 棣栫増瀹屾垚锛屽緟 Docker 楠岃瘉 |
| Security Engineer | 濞佽儊寤烘ā銆佹潈闄愩€侀殣绉佸畨鍏?| API/鍒嗕韩/涓婁紶/娉ㄩ攢瀹夊叏鍩虹嚎 | `docs/security/` | M3 瀹夊叏娴嬭瘯娓呭崟鍜屽畨鍏ㄩ獙鏀跺叧鍙ｈˉ榻?|
| Compliance Auditor | 闅愮銆佸妗堛€佸晢搴楀鏍?| CP-01 鑷?CP-03 鍚堣娓呭崟 | `docs/compliance/` | 棣栫増瀹屾垚 |
| App Store Optimizer | 涓婃灦绱犳潗鍜?ASO | CP-06銆丆P-07 涓婃灦鏉愭枡缁撴瀯 | `docs/store/` | 棣栫増瀹屾垚 |
| Technical Writer | 鏂囨。涓€鑷存€у拰寮€鍙戣€呮枃妗?| 鏁寸悊杩愯璇存槑銆佹帴鍙ｆ枃妗ｇ储寮?| `docs/dev/`銆乣README.md` | 棣栫増瀹屾垚 |
| Code Reviewer | 璐ㄩ噺闂ㄧ | 姣忎釜閲嶈妯″潡瀹屾垚鍚庡仛瀹℃煡 | 鍏ㄤ粨鍙瀹℃煡锛屽繀瑕佹椂缁欎慨澶嶅缓璁?| 宸插畬鎴愪笂浼犲畨鍏ㄣ€佽褰?CRUD銆佽褰曚粨鍌ㄨ竟鐣屻€佷綅缃?CRUD銆佺敓鎴愪换鍔?`recordIds`/`fileIds`/`locationIds` 鏍￠獙鍜岀敓鎴愪换鍔′粨鍌ㄥ苟鍙戝箓绛変慨澶嶇獎鑼冨洿瀹℃煡锛涜褰曚粨鍌ㄨ竟鐣屼腑鈥滄洿鏂?鍒犻櫎渚濊禆鍐呭瓨寮曠敤鈥濈殑 Important 宸查€氳繃鏄惧紡 `save` 鍜屽揩鐓у瀷浠撳偍娴嬭瘯闂幆锛涗綅缃?PATCH 鍘熷瓙鎬ч樆濉為棶棰樺凡闂幆锛涘綋鍓嶄細璇濈己灏戠洿鎺ヨ皟搴?Code Reviewer 浠ｇ悊鐨勫伐鍏凤紝鏈壒 JDBC 浠撳偍銆乂3 杩佺Щ鍜?profile 闅旂鍏堢敱鏈湴鍙瀹℃煡涓庢祴璇曞厹搴?|

## 3. 棣栨壒骞惰浠诲姟

| 鎵规 | 浠诲姟缂栧彿 | 浠ｇ悊 | 浜や粯鐗?| 楠屾敹璇佹嵁 |
|---|---|---|---|---|
| 绗?1 鎵?| FL-01 | Mobile App Builder | `apps/mobile` Flutter 宸ョ▼缁撴瀯銆佹牳蹇冪洰褰曘€佽矾鐢卞拰闅愮鍚姩绾︽潫璇存槑 | 鏂囦欢瀛樺湪锛涚粨鏋勭鍚?`app/core/shared/features`锛汧lutter 缂哄け鏃舵彁渚涘彲瀹℃煡楠ㄦ灦 |
| 绗?1 鎵?| API-01銆乄K-01 | Backend Architect | `services/api`銆乣services/worker` Spring Boot 宸ョ▼楠ㄦ灦鍜屽仴搴锋鏌?浠诲姟鐘舵€佹帴鍙?| Maven 椤圭洰鏂囦欢瀛樺湪锛汮DK 17 鐜涓嬪彲缂栬瘧锛涘綋鍓嶆湰鏈鸿褰?Java 8 闄愬埗 |
| 绗?1 鎵?| DB-01銆丏B-02銆丏B-03 | Database Optimizer | `database/migrations/V1__initial_schema.sql` 鍜岀储寮?绾︽潫璇存槑 | 瑕嗙洊鏍稿績琛ㄣ€佹灇涓俱€佺储寮曪紱鍙 PostgreSQL 杩佺Щ宸ュ叿鎵ц |
| 绗?1 鎵?| WEB-01 | Frontend Developer | `apps/web` Next.js 璺敱楠ㄦ灦锛屽惈鍏紑鍒嗕韩椤点€佸け鏁堥〉銆佷妇鎶ラ〉銆佸悗鍙板叆鍙?| Node 鐜鍙畨瑁呬緷璧栧苟鍚姩锛涢〉闈㈣矾鐢辨枃浠跺瓨鍦?|
| 绗?1 鎵?| OPS-01銆丱PS-02 | DevOps Automator | 鏈湴寮€鍙戠幆澧冭鏄庛€丆I 鍒濈増銆佺幆澧冨彉閲忔牱渚?| `docker-compose`銆丆I 閰嶇疆銆乣.env.example` 瀛樺湪 |
| 绗?1 鎵?| QA-01銆丵A-02 | Security Engineer | 瀹夊叏娴嬭瘯鍜屽▉鑳佸缓妯″熀绾?| 瑕嗙洊 IDOR銆佽秺鏉冦€佷笂浼犮€佸垎浜?token銆佺煭淇￠檺娴併€佹敞閿€閾捐矾 |

## 4. M2 妫€鏌ユ竻鍗?
| 妫€鏌ラ」 | 鐩爣鐘舵€?| 褰撳墠鐘舵€?|
|---|---|---|
| Flutter 宸ョ▼楠ㄦ灦 | `apps/mobile` 瀛樺湪锛屾牳蹇冩ā鍧楃洰褰曢綈鍏?| 宸茶惤鍦帮紱鏈満缂?Flutter SDK锛屾湭杩愯 `flutter test` |
| API 宸ョ▼楠ㄦ灦 | `services/api` 瀛樺湪锛屽仴搴锋鏌ュ拰缁熶竴鍝嶅簲鍩虹鍙 | 宸茶惤鍦帮紱浣跨敤鏈満 JDK 21 涓存椂鐜杩愯 `mvn test` 閫氳繃 |
| Worker 宸ョ▼楠ㄦ灦 | `services/worker` 瀛樺湪锛屼换鍔＄姸鎬佹満鍜?Redis Stream 濂戠害鍙 | 宸茶惤鍦帮紱浣跨敤鏈満 JDK 21 涓存椂鐜杩愯 `mvn test` 閫氳繃 |
| 鏁版嵁搴撹縼绉?| 鍒濆 DDL 杩佺Щ鑴氭湰瀛樺湪锛岃鐩栨牳蹇冭〃涓庣储寮?| 宸茶惤鍦帮紱闈欐€佹鏌ラ€氳繃锛屾柊澧?`privacy_consents`銆乣share_token_hash`銆乂2 璁板綍/鏂囦欢/鍦扮偣缁勫悎褰掑睘绾︽潫鍜?V3 閫氱敤骞傜瓑閿〃锛涙湰鏈虹己 `psql` 鏈疄搴撴墽琛?|
| Next.js Web | `apps/web` 瀛樺湪锛屽叕寮€鍒嗕韩涓庡悗鍙拌矾鐢卞垎鍖烘竻鏅?| 宸茶惤鍦帮紱`npm test` 鍜?`npm run build` 閫氳繃 |
| 鏈湴寮€鍙戠幆澧?| 渚濊禆銆佺幆澧冨彉閲忋€丏ocker Compose 鎴栨浛浠ｈ鏄庨綈澶?| 宸茶惤鍦帮紱鏈満缂?Docker 鏈惎鍔ㄥ鍣?|
| 瀹夊叏鍩虹嚎 | 濞佽儊妯″瀷鍜岀涓€鎵瑰畨鍏ㄦ祴璇曟竻鍗曞瓨鍦?| 宸茶惤鍦帮紱M3 閴存潈銆両DOR銆佷笂浼犮€佸垎浜€丄I 鍐呭瀹夊叏娴嬭瘯椤瑰凡琛ラ綈 |
| 楠岃瘉璁板綍 | 鑳借鏄庡摢浜涘懡浠ゅ凡杩愯銆佸摢浜涘彈鏈満宸ュ叿閾鹃檺鍒?| 宸茶惤鍦帮紝瑙?`docs/闅忓繂APP绗竴闃舵M2楠岃瘉璁板綍.md` |

## 5. 褰撳墠鏈満绾︽潫

- `flutter` 鍛戒护褰撳墠涓嶅彲鐢紝Flutter 瀹㈡埛绔鎵逛互宸ョ▼楠ㄦ灦鍜屾枃浠剁粨鏋勮惤鍦颁负涓伙紝瀹屾暣缂栬瘧闇€瀹夎 Flutter SDK 鍚庨獙璇併€?- 褰撳墠榛樿 `java -version` 浠嶄负 Java 8锛涙湰鏈哄悓鏃跺瓨鍦?VS Code 鎵╁睍鑷甫 JDK 21锛屽彲涓存椂璁剧疆 `JAVA_HOME` 鍚庤繍琛?API 鍜?Worker 娴嬭瘯銆?- Node.js 涓?npm 褰撳墠鍙敤锛屽彲浼樺厛楠岃瘉 Next.js/Web 鐩稿叧鑴氭墜鏋躲€?- `docker` 鍜?`psql` 鍛戒护褰撳墠涓嶅彲鐢紝鏁版嵁搴撳疄搴撹縼绉诲拰鏈湴渚濊禆瀹瑰櫒浠嶉渶瀹夎宸ュ叿鍚庨獙璇併€?
## 6. 鎵ц瑙勫垯

- 鎵€鏈変唬鐞嗕笉寰楀洖婊氬叾浠栦唬鐞嗘垨鐢ㄦ埛宸叉湁鏀瑰姩銆?- 姣忎釜浠ｇ悊鍙啓鍏ヨ嚜宸辫礋璐ｇ殑鐩綍锛岃法鐩綍淇敼闇€鍦ㄦ渶缁堟姤鍛婁腑璇存槑銆?- 姣忎釜妯″潡蹇呴』淇濈暀鍙獙璇佽瘉鎹細鏂囦欢璺緞銆佸懡浠ゃ€佺粨鏋滃拰闄愬埗銆?- 浠ｇ爜杩涘叆 M3 鍓嶅繀椤荤粡杩?Code Reviewer 瀹℃煡锛屽苟琛ラ綈蹇呰娴嬭瘯銆?## 7. 2026-06-05 鐪嬫澘鏇存柊

| 椤圭洰 | 鐘舵€?| 璇存槑 |
|---|---|---|
| 鐢熸垚浠诲姟鏁版嵁搴撲粨鍌ㄥ垏鐗?| `DONE_WITH_CONCERNS` | 宸插畬鎴愪粨鍌ㄨ竟鐣屻€侀粯璁ゅ唴瀛樺疄鐜般€乣db` profile JDBC 瀹炵幇銆佸箓绛夋槧灏勪簨鍔″啓鍏ュ拰鍥炲綊娴嬭瘯銆?|
| 鐢熸垚浠诲姟鐪熷疄寮傛闂幆 | `TODO` | 浠嶉渶琛?Redis Stream 鍐欏叆銆乄orker 娑堣垂銆佷换鍔＄姸鎬佹満銆侀噸璇曘€佸彇娑堝拰鐪熷疄 PostgreSQL/Flyway 瀹炲簱楠岃瘉銆?|
