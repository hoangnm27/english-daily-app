# Builds app/src/main/assets/content/ipa.json - the 44 English sounds (RP set used by most IPA charts).
# Video links point to the playlists named in the roadmap video:
#   US: Rachel's English "IPA - International Phonetic Alphabet"
#   UK: English with Lucy "British English Pronunciation"
import json, os
US_V, US_D, US_C = "c97xwLdSsXU", "XajvB178Hhs", "b_qcAuHhJIc"
UK_GEN = "HRNsqoFMkes"
S = [
 # id, symbol, group, examples, tipVi, pairs, videoUs, videoUk
 ("i_long","iː","long_vowel",["see","meet","team"],"Kéo dài, miệng cười nhẹ, lưỡi cao. Khác /ɪ/ ngắn.",[["sheep","ship"],["leave","live"]],US_V,UK_GEN),
 ("i_short","ɪ","short_vowel",["sit","bug","fix"],"Ngắn, thả lỏng, giữa 'i' và 'ê' tiếng Việt. Đừng kéo dài.",[["ship","sheep"],["bit","beat"]],US_V,UK_GEN),
 ("u_short","ʊ","short_vowel",["book","good","put"],"Ngắn, môi tròn nhẹ, không kéo dài như /uː/.",[["full","fool"],["pull","pool"]],US_V,UK_GEN),
 ("u_long","uː","long_vowel",["food","new","two"],"Kéo dài, môi tròn chu ra.",[["pool","pull"],["Luke","look"]],US_V,UK_GEN),
 ("e","e","short_vowel",["bed","test","help"],"Như 'e' tiếng Việt nhưng ngắn, miệng mở vừa.",[["bed","bad"],["men","man"]],US_V,UK_GEN),
 ("schwa","ə","short_vowel",["about","banana","teacher"],"Âm yếu nhất, rất nhẹ và ngắn, dùng ở âm tiết không nhấn. Bí quyết nói tự nhiên.",[["a","the"]],US_V,"Nco2ifowuTk"),
 ("er_long","ɜː","long_vowel",["work","first","bird"],"Kéo dài, lưỡi giữa miệng. Giọng Mỹ có cong lưỡi /r/.",[["work","walk"],["bird","bad"]],US_V,UK_GEN),
 ("or_long","ɔː","long_vowel",["call","door","talk"],"Kéo dài, môi tròn, miệng mở vừa.",[["walk","work"],["caught","cot"]],US_V,UK_GEN),
 ("ae","æ","short_vowel",["cat","bad","app"],"Mở miệng rộng, giữa 'a' và 'e'. Hay bị đọc thành 'e'.",[["bad","bed"],["man","men"]],US_V,UK_GEN),
 ("uh","ʌ","short_vowel",["cup","bug","run"],"Ngắn, miệng mở vừa, giống 'â' tiếng Việt.",[["cup","cap"],["much","match"]],US_V,UK_GEN),
 ("a_long","ɑː","long_vowel",["car","start","father"],"Kéo dài, mở miệng rộng, lưỡi thấp.",[["heart","hat"],["cart","cut"]],US_V,UK_GEN),
 ("o_short","ɒ","short_vowel",["hot","stop","job"],"Giọng Anh: ngắn, môi hơi tròn. Giọng Mỹ đọc gần /ɑː/.",[["cot","caught"],["stop","step"]],US_V,UK_GEN),
 ("ia","ɪə","diphthong",["here","near","clear"],"Trượt từ /ɪ/ sang /ə/. Giọng Mỹ thêm /r/.",[["here","hair"]],US_D,"hNTgpeaEFk4"),
 ("ea","eə","diphthong",["hair","care","where"],"Trượt từ /e/ sang /ə/. Giọng Mỹ thêm /r/.",[["hair","here"]],US_D,"ElcNBKKTVBA"),
 ("ei","eɪ","diphthong",["day","name","make"],"Trượt từ /e/ sang /ɪ/, như 'ây'.",[["late","let"],["main","men"]],US_D,UK_GEN),
 ("ua","ʊə","diphthong",["sure","tour","pure"],"Trượt từ /ʊ/ sang /ə/. Nhiều người nói /ɔː/.",[["tour","tore"]],US_D,UK_GEN),
 ("oi","ɔɪ","diphthong",["boy","join","choice"],"Trượt từ /ɔ/ sang /ɪ/, như 'oi'.",[["boy","buy"]],US_D,UK_GEN),
 ("ai","aɪ","diphthong",["time","fine","buy"],"Trượt từ /a/ sang /ɪ/, như 'ai'.",[["buy","boy"],["light","late"]],US_D,UK_GEN),
 ("ou","əʊ","diphthong",["go","no","phone"],"Giọng Anh /əʊ/, giọng Mỹ /oʊ/: trượt và tròn môi dần.",[["coat","caught"]],US_D,"-DEMkOx42_M"),
 ("au","aʊ","diphthong",["now","out","house"],"Trượt từ /a/ sang /ʊ/, như 'ao'.",[["now","no"]],US_D,UK_GEN),
 ("p","p","consonant",["pen","app","stop"],"Bật hơi mạnh ở đầu từ. Cuối từ phải đóng môi rõ.",[["pen","ben"],["cap","cab"]],US_C,UK_GEN),
 ("b","b","consonant",["bug","job","build"],"Hữu thanh, rung cổ. Cuối từ vẫn phải phát âm.",[["bat","pat"]],US_C,UK_GEN),
 ("t","t","consonant",["test","ten","late"],"Bật hơi, đầu lưỡi chạm lợi trên. Không đọc như 'th' tiếng Việt.",[["ten","den"],["write","ride"]],US_C,"vv7cBMCBUdk"),
 ("d","d","consonant",["day","need","did"],"Hữu thanh. Đuôi -ed sau âm hữu thanh đọc /d/.",[["dime","time"]],US_C,"vv7cBMCBUdk"),
 ("k","k","consonant",["code","click","back"],"Bật hơi. Cuối từ (back, check) phải bật nhẹ, không nuốt.",[["coat","goat"],["back","bag"]],US_C,UK_GEN),
 ("g","g","consonant",["go","bug","login"],"Hữu thanh, rung cổ.",[["goat","coat"]],US_C,UK_GEN),
 ("f","f","consonant",["fix","fine","off"],"Răng trên chạm môi dưới, thổi hơi.",[["fan","van"],["fine","pine"]],US_C,UK_GEN),
 ("v","v","consonant",["very","have","video"],"Như /f/ nhưng rung cổ. Đừng đọc thành /w/ hay /b/.",[["van","fan"],["vest","west"]],US_C,UK_GEN),
 ("th_voiceless","θ","consonant",["think","three","month"],"Đặt lưỡi giữa hai răng, thổi hơi. Không đọc thành 't' hay 's'.",[["think","sink"],["three","tree"]],US_C,UK_GEN),
 ("th_voiced","ð","consonant",["this","the","they"],"Lưỡi giữa hai răng, rung cổ. Không đọc thành 'đ' hay 'z'.",[["they","day"],["then","zen"]],US_C,UK_GEN),
 ("s","s","consonant",["see","test","bus"],"Âm 's' cuối từ rất quan trọng (số nhiều, ngôi thứ ba).",[["sink","think"],["sip","ship"]],US_C,UK_GEN),
 ("z","z","consonant",["zoo","is","bugs"],"Như /s/ nhưng rung cổ. Đuôi -s sau âm hữu thanh đọc /z/.",[["zip","sip"]],US_C,UK_GEN),
 ("sh","ʃ","consonant",["she","ship","push"],"Môi chu ra, như 's' nặng tiếng Việt.",[["ship","sip"],["shoes","choose"]],US_C,UK_GEN),
 ("zh","ʒ","consonant",["usually","vision","measure"],"Như /ʃ/ nhưng rung cổ.",[["vision","fission"]],US_C,UK_GEN),
 ("ch","tʃ","consonant",["check","chat","watch"],"Bắt đầu bằng /t/ rồi /ʃ/, như 'ch' bật mạnh.",[["chair","share"],["chip","ship"]],US_C,UK_GEN),
 ("j","dʒ","consonant",["job","just","page"],"Như /tʃ/ nhưng rung cổ. Không đọc thành 'z' hay 'gi'.",[["jeep","cheap"]],US_C,UK_GEN),
 ("m","m","consonant",["meet","team","more"],"Mím môi, âm mũi. Cuối từ phải mím môi.",[["mice","nice"]],US_C,UK_GEN),
 ("n","n","consonant",["new","ten","run"],"Đầu lưỡi chạm lợi trên, âm mũi.",[["night","light"],["sin","sing"]],US_C,UK_GEN),
 ("ng","ŋ","consonant",["sing","testing","long"],"Cuống lưỡi chạm vòm mềm, như 'ng' tiếng Việt. Đuôi -ing không đọc /n/.",[["sing","sin"],["thing","thin"]],US_C,UK_GEN),
 ("h","h","consonant",["help","how","hello"],"Chỉ thổi hơi nhẹ, không khàn như 'h' tiếng Việt.",[["hat","at"],["high","eye"]],US_C,UK_GEN),
 ("l","l","consonant",["log","please","feel"],"Đầu lưỡi chạm lợi trên. 'l' cuối từ (feel, call) phải giữ lưỡi.",[["light","right"],["long","wrong"]],US_C,UK_GEN),
 ("r","r","consonant",["run","bug report","very"],"Cong lưỡi, không chạm vòm, môi hơi tròn. Không rung như 'r' tiếng Việt.",[["right","light"],["read","lead"]],US_C,UK_GEN),
 ("w","w","consonant",["work","we","window"],"Chu môi tròn rồi mở ra nhanh.",[["west","vest"],["wine","vine"]],US_C,UK_GEN),
 ("y","j","consonant",["yes","you","year"],"Như 'd' miền Nam: 'yes' đọc 'iét'.",[["yet","jet"],["year","ear"]],US_C,UK_GEN),
]
out = {"sounds":[dict(id=a,symbol=b,group=c,examples=d,tipVi=e,pairs=f,videoUs=g,videoUk=h) for a,b,c,d,e,f,g,h in S]}
assert len(out["sounds"]) == 44, len(out["sounds"])
p = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "content", "ipa.json")
json.dump(out, open(p, "w", encoding="utf-8", newline="\n"), ensure_ascii=False, indent=1)
print("ipa sounds:", len(out["sounds"]))
