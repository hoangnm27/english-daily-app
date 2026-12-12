"""Writes the kids' word, rhyme, phonics, sight-word and phrase packs to app/src/main/assets/kids/.

Pictures are system emoji, stored as hex code points ("1F436") so the JSON stays plain ASCII apart
from Vietnamese text. Sources:
- Words, phrases and Vietnamese meanings: written for this app.
- Nursery rhymes: traditional, public domain (texts as in 19th-century collections).
- Phonics order: Letters and Sounds (Department for Education, 2007, Open Government Licence v3.0).
- Sight words: the Dolch lists (1936/1948), public domain.

Usage: python tools/build_kids_content.py
"""
import json
import os

OUT = "app/src/main/assets/kids"
ALL = ["3-5", "6-8", "9-12"]
YOUNG = ["3-5", "6-8"]
OLDER = ["6-8", "9-12"]

# topic id, Vietnamese title, icon, bands, [(english, vietnamese, emoji)]
WORDS = [
    ("animals", "Con vật", "1F436", ALL, [
        ("dog", "con chó", "1F415"), ("cat", "con mèo", "1F408"), ("bird", "con chim", "1F426"), ("fish", "con cá", "1F41F"),
        ("cow", "con bò", "1F404"), ("pig", "con lợn", "1F416"), ("duck", "con vịt", "1F986"), ("chicken", "con gà", "1F414"),
        ("horse", "con ngựa", "1F40E"), ("sheep", "con cừu", "1F411"), ("rabbit", "con thỏ", "1F407"), ("elephant", "con voi", "1F418"),
        ("lion", "con sư tử", "1F981"), ("monkey", "con khỉ", "1F412"), ("tiger", "con hổ", "1F405"), ("frog", "con ếch", "1F438"),
    ]),
    ("colours", "Màu sắc", "1F3A8", ALL, [
        ("red", "màu đỏ", "1F534"), ("orange", "màu cam", "1F7E0"), ("yellow", "màu vàng", "1F7E1"), ("green", "màu xanh lá", "1F7E2"),
        ("blue", "màu xanh dương", "1F535"), ("purple", "màu tím", "1F7E3"), ("brown", "màu nâu", "1F7E4"), ("black", "màu đen", "26AB"),
        ("white", "màu trắng", "26AA"),
    ]),
    ("numbers", "Số đếm", "1F522", ALL, [
        ("one", "một", "0031-FE0F-20E3"), ("two", "hai", "0032-FE0F-20E3"), ("three", "ba", "0033-FE0F-20E3"),
        ("four", "bốn", "0034-FE0F-20E3"), ("five", "năm", "0035-FE0F-20E3"), ("six", "sáu", "0036-FE0F-20E3"),
        ("seven", "bảy", "0037-FE0F-20E3"), ("eight", "tám", "0038-FE0F-20E3"), ("nine", "chín", "0039-FE0F-20E3"),
        ("ten", "mười", "1F51F"),
    ]),
    ("fruit", "Hoa quả", "1F34E", ALL, [
        ("apple", "quả táo", "1F34E"), ("banana", "quả chuối", "1F34C"), ("orange", "quả cam", "1F34A"), ("grapes", "quả nho", "1F347"),
        ("strawberry", "quả dâu tây", "1F353"), ("watermelon", "quả dưa hấu", "1F349"), ("mango", "quả xoài", "1F96D"),
        ("pineapple", "quả dứa", "1F34D"), ("lemon", "quả chanh", "1F34B"), ("cherry", "quả anh đào", "1F352"),
    ]),
    ("food", "Đồ ăn", "1F35A", ALL, [
        ("rice", "cơm", "1F35A"), ("bread", "bánh mì", "1F35E"), ("egg", "quả trứng", "1F95A"), ("milk", "sữa", "1F95B"),
        ("water", "nước", "1F4A7"), ("cake", "bánh ngọt", "1F370"), ("ice cream", "kem", "1F366"), ("noodles", "mì", "1F35C"),
        ("pizza", "bánh pizza", "1F355"), ("carrot", "cà rốt", "1F955"), ("corn", "ngô", "1F33D"), ("cookie", "bánh quy", "1F36A"),
    ]),
    ("family", "Gia đình", "1F46A", ALL, [
        ("mother", "mẹ", "1F469"), ("father", "bố", "1F468"), ("baby", "em bé", "1F476"), ("sister", "chị / em gái", "1F467"),
        ("brother", "anh / em trai", "1F466"), ("grandmother", "bà", "1F475"), ("grandfather", "ông", "1F474"),
        ("family", "gia đình", "1F46A"),
    ]),
    ("body", "Cơ thể", "1F590", ALL, [
        ("eye", "mắt", "1F441-FE0F"), ("ear", "tai", "1F442"), ("nose", "mũi", "1F443"), ("mouth", "miệng", "1F444"),
        ("hand", "bàn tay", "270B"), ("foot", "bàn chân", "1F9B6"), ("leg", "chân", "1F9B5"), ("arm", "cánh tay", "1F4AA"),
        ("tooth", "răng", "1F9B7"), ("tongue", "lưỡi", "1F445"),
    ]),
    ("toys", "Đồ chơi", "1F9F8", ALL, [
        ("ball", "quả bóng", "26BD"), ("teddy bear", "gấu bông", "1F9F8"), ("kite", "cái diều", "1FA81"), ("balloon", "bóng bay", "1F388"),
        ("drum", "cái trống", "1F941"), ("robot", "người máy", "1F916"), ("blocks", "đồ xếp hình", "1F9E9"), ("yo-yo", "con quay yo-yo", "1FA80"),
    ]),
    ("transport", "Xe cộ", "1F697", ALL, [
        ("car", "ô tô", "1F697"), ("bus", "xe buýt", "1F68C"), ("bike", "xe đạp", "1F6B2"), ("train", "tàu hoả", "1F686"),
        ("plane", "máy bay", "2708-FE0F"), ("boat", "cái thuyền", "26F5"), ("truck", "xe tải", "1F69A"), ("motorbike", "xe máy", "1F3CD-FE0F"),
        ("helicopter", "trực thăng", "1F681"), ("taxi", "xe taxi", "1F695"),
    ]),
    ("weather", "Thời tiết", "26C5", ALL, [
        ("sun", "mặt trời", "2600-FE0F"), ("rain", "mưa", "1F327-FE0F"), ("cloud", "mây", "2601-FE0F"), ("snow", "tuyết", "2744-FE0F"),
        ("wind", "gió", "1F32C-FE0F"), ("rainbow", "cầu vồng", "1F308"), ("moon", "mặt trăng", "1F319"), ("star", "ngôi sao", "2B50"),
    ]),
    ("clothes", "Quần áo", "1F455", ALL, [
        ("shirt", "áo sơ mi", "1F455"), ("T-shirt", "áo phông", "1F455"), ("dress", "váy", "1F457"), ("hat", "cái mũ", "1F452"),
        ("shoes", "đôi giày", "1F45F"), ("socks", "đôi tất", "1F9E6"), ("coat", "áo khoác", "1F9E5"), ("trousers", "quần dài", "1F456"),
        ("glasses", "kính", "1F453"), ("scarf", "khăn quàng", "1F9E3"),
    ]),
    ("feelings", "Cảm xúc", "1F600", ALL, [
        ("happy", "vui", "1F600"), ("sad", "buồn", "1F622"), ("angry", "tức giận", "1F620"), ("tired", "mệt", "1F62B"),
        ("scared", "sợ", "1F628"), ("surprised", "ngạc nhiên", "1F62E"), ("sleepy", "buồn ngủ", "1F62A"), ("silly", "nghịch ngợm", "1F61C"),
    ]),
    ("actions", "Hành động", "1F3C3", ALL, [
        ("run", "chạy", "1F3C3"), ("swim", "bơi", "1F3CA"), ("dance", "nhảy múa", "1F483"), ("sing", "hát", "1F3A4"),
        ("read", "đọc", "1F4D6"), ("write", "viết", "270D-FE0F"), ("sleep", "ngủ", "1F634"), ("eat", "ăn", "1F37D-FE0F"),
        ("drink", "uống", "1F964"), ("clap", "vỗ tay", "1F44F"), ("wave", "vẫy tay", "1F44B"), ("climb", "leo", "1F9D7"),
    ]),
    ("nature", "Thiên nhiên", "1F333", ALL, [
        ("tree", "cái cây", "1F333"), ("flower", "bông hoa", "1F33C"), ("leaf", "chiếc lá", "1F343"), ("mountain", "núi", "26F0-FE0F"),
        ("sea", "biển", "1F30A"), ("river", "dòng sông", "1F3DE-FE0F"), ("fire", "lửa", "1F525"), ("rock", "hòn đá", "1FAA8"),
    ]),
    ("sea", "Dưới biển", "1F433", ALL, [
        ("whale", "cá voi", "1F433"), ("dolphin", "cá heo", "1F42C"), ("octopus", "bạch tuộc", "1F419"), ("crab", "con cua", "1F980"),
        ("shark", "cá mập", "1F988"), ("turtle", "con rùa", "1F422"), ("shell", "vỏ sò", "1F41A"), ("penguin", "chim cánh cụt", "1F427"),
    ]),
    ("home", "Trong nhà", "1F3E0", ALL, [
        ("house", "ngôi nhà", "1F3E0"), ("bed", "cái giường", "1F6CF-FE0F"), ("door", "cánh cửa", "1F6AA"), ("chair", "cái ghế", "1FA91"),
        ("cup", "cái cốc", "2615"), ("phone", "điện thoại", "1F4F1"), ("television", "ti vi", "1F4FA"), ("light", "đèn", "1F4A1"),
        ("key", "chìa khoá", "1F511"), ("clock", "đồng hồ", "1F570-FE0F"),
    ]),
    ("school", "Ở trường", "1F3EB", OLDER, [
        ("school", "trường học", "1F3EB"), ("teacher", "cô / thầy giáo", "1F9D1-200D-1F3EB"), ("book", "quyển sách", "1F4D5"),
        ("pencil", "bút chì", "270F-FE0F"), ("pen", "bút bi", "1F58A-FE0F"), ("ruler", "thước kẻ", "1F4CF"), ("scissors", "cái kéo", "2702-FE0F"),
        ("bag", "cặp sách", "1F392"), ("computer", "máy tính", "1F4BB"), ("paint", "màu vẽ", "1F58C-FE0F"),
    ]),
    ("jobs", "Nghề nghiệp", "1F9D1-200D-1F692", OLDER, [
        ("doctor", "bác sĩ", "1F9D1-200D-2695-FE0F"), ("farmer", "nông dân", "1F9D1-200D-1F33E"), ("cook", "đầu bếp", "1F9D1-200D-1F373"),
        ("police officer", "cảnh sát", "1F46E"), ("firefighter", "lính cứu hoả", "1F9D1-200D-1F692"), ("pilot", "phi công", "1F9D1-200D-2708-FE0F"),
        ("singer", "ca sĩ", "1F9D1-200D-1F3A4"), ("scientist", "nhà khoa học", "1F9D1-200D-1F52C"), ("artist", "hoạ sĩ", "1F9D1-200D-1F3A8"),
    ]),
    ("sports", "Thể thao", "26BD", OLDER, [
        ("football", "bóng đá", "26BD"), ("basketball", "bóng rổ", "1F3C0"), ("tennis", "quần vợt", "1F3BE"), ("badminton", "cầu lông", "1F3F8"),
        ("volleyball", "bóng chuyền", "1F3D0"), ("table tennis", "bóng bàn", "1F3D3"), ("swimming", "bơi lội", "1F3CA"), ("skating", "trượt băng", "26F8-FE0F"),
    ]),
    ("places", "Nơi chốn", "1F3D9-FE0F", ["9-12"], [
        ("hospital", "bệnh viện", "1F3E5"), ("park", "công viên", "1F3DE-FE0F"), ("zoo", "sở thú", "1F992"), ("market", "chợ", "1F6D2"),
        ("library", "thư viện", "1F4DA"), ("beach", "bãi biển", "1F3D6-FE0F"), ("cinema", "rạp chiếu phim", "1F3AC"), ("bank", "ngân hàng", "1F3E6"),
        ("restaurant", "nhà hàng", "1F37D-FE0F"), ("airport", "sân bay", "1F6EB"),
    ]),
]

# Traditional nursery rhymes (public domain). title, icon, bands, lines
RHYMES = [
    ("Twinkle, Twinkle, Little Star", "2B50", ALL, [
        "Twinkle, twinkle, little star,", "How I wonder what you are!", "Up above the world so high,",
        "Like a diamond in the sky.", "Twinkle, twinkle, little star,", "How I wonder what you are!"]),
    ("Baa, Baa, Black Sheep", "1F411", ALL, [
        "Baa, baa, black sheep,", "Have you any wool?", "Yes sir, yes sir,", "Three bags full.",
        "One for the master,", "One for the dame,", "And one for the little boy", "Who lives down the lane."]),
    ("Humpty Dumpty", "1F95A", ALL, [
        "Humpty Dumpty sat on a wall,", "Humpty Dumpty had a great fall.", "All the king's horses and all the king's men",
        "Couldn't put Humpty together again."]),
    ("Hickory Dickory Dock", "1F42D", ALL, [
        "Hickory, dickory, dock.", "The mouse ran up the clock.", "The clock struck one,", "The mouse ran down,",
        "Hickory, dickory, dock."]),
    ("Rain, Rain, Go Away", "1F327-FE0F", ALL, [
        "Rain, rain, go away,", "Come again another day.", "Little children want to play.", "Rain, rain, go away."]),
    ("Row, Row, Row Your Boat", "26F5", ALL, [
        "Row, row, row your boat,", "Gently down the stream.", "Merrily, merrily, merrily, merrily,", "Life is but a dream."]),
    ("Hot Cross Buns", "1F35E", ALL, [
        "Hot cross buns!", "Hot cross buns!", "One a penny, two a penny,", "Hot cross buns!"]),
    ("One, Two, Buckle My Shoe", "1F45E", ALL, [
        "One, two, buckle my shoe.", "Three, four, knock at the door.", "Five, six, pick up sticks.",
        "Seven, eight, lay them straight.", "Nine, ten, a big fat hen."]),
    ("Mary Had a Little Lamb", "1F411", ALL, [
        "Mary had a little lamb,", "Its fleece was white as snow.", "And everywhere that Mary went,",
        "The lamb was sure to go."]),
    ("Jack and Jill", "26F0-FE0F", ALL, [
        "Jack and Jill went up the hill", "To fetch a pail of water.", "Jack fell down and broke his crown,",
        "And Jill came tumbling after."]),
    ("Pat-a-cake", "1F370", ALL, [
        "Pat-a-cake, pat-a-cake, baker's man,", "Bake me a cake as fast as you can.", "Pat it and prick it and mark it with B,",
        "And put it in the oven for baby and me."]),
    ("Old MacDonald Had a Farm", "1F404", ALL, [
        "Old MacDonald had a farm, E-I-E-I-O.", "And on that farm he had a cow, E-I-E-I-O.", "With a moo moo here and a moo moo there,",
        "Here a moo, there a moo, everywhere a moo moo.", "Old MacDonald had a farm, E-I-E-I-O."]),
    ("The Wheels on the Bus", "1F68C", ALL, [
        "The wheels on the bus go round and round,", "Round and round, round and round.", "The wheels on the bus go round and round,",
        "All through the town."]),
    ("If You're Happy and You Know It", "1F44F", ALL, [
        "If you're happy and you know it, clap your hands.", "If you're happy and you know it, clap your hands.",
        "If you're happy and you know it, then your face will surely show it.", "If you're happy and you know it, clap your hands."]),
    ("Head, Shoulders, Knees and Toes", "1F9D2", ALL, [
        "Head, shoulders, knees and toes, knees and toes.", "Head, shoulders, knees and toes, knees and toes.",
        "And eyes and ears and mouth and nose.", "Head, shoulders, knees and toes, knees and toes."]),
    ("Little Bo Peep", "1F411", ALL, [
        "Little Bo Peep has lost her sheep,", "And doesn't know where to find them.", "Leave them alone, and they'll come home,",
        "Wagging their tails behind them."]),
]

# Letters and Sounds phases 2, 3 and 5: grapheme, example words (word, emoji or "")
PHONICS = [
    ("Phase 2", YOUNG, [
        ("s", [("sun", "2600-FE0F"), ("sock", "1F9E6")]), ("a", [("apple", "1F34E"), ("ant", "1F41C")]),
        ("t", [("tap", "1F6B0"), ("tent", "26FA")]), ("p", [("pig", "1F416"), ("pen", "1F58A-FE0F")]),
        ("i", [("insect", "1F41B"), ("ink", "")]), ("n", [("net", "1F945"), ("nut", "1F95C")]),
        ("m", [("map", "1F5FA-FE0F"), ("moon", "1F319")]), ("d", [("dog", "1F415"), ("duck", "1F986")]),
        ("g", [("gate", "1F6AA"), ("goat", "1F410")]), ("o", [("octopus", "1F419"), ("orange", "1F34A")]),
        ("c", [("cat", "1F408"), ("cup", "2615")]), ("k", [("kite", "1FA81"), ("king", "1F934")]),
        ("ck", [("duck", "1F986"), ("sock", "1F9E6")]), ("e", [("egg", "1F95A"), ("elephant", "1F418")]),
        ("u", [("umbrella", "2602-FE0F"), ("up", "2B06-FE0F")]), ("r", [("rabbit", "1F407"), ("red", "1F534")]),
        ("h", [("hat", "1F452"), ("hen", "1F414")]), ("b", [("ball", "26BD"), ("bus", "1F68C")]),
        ("f", [("fish", "1F41F"), ("fan", "1FAAD")]), ("ff", [("off", ""), ("puff", "")]),
        ("l", [("leg", "1F9B5"), ("lion", "1F981")]), ("ll", [("bell", "1F514"), ("doll", "")]),
        ("ss", [("kiss", "1F48B"), ("dress", "1F457")]),
    ]),
    ("Phase 3", YOUNG + ["9-12"], [
        ("j", [("jam", "1F36F"), ("jug", "")]), ("v", [("van", "1F690"), ("vet", "")]), ("w", [("web", "1F578-FE0F"), ("watch", "231A")]),
        ("x", [("box", "1F4E6"), ("fox", "1F98A")]), ("y", [("yes", "2705"), ("yo-yo", "1FA80")]), ("z", [("zip", "1F910"), ("zoo", "1F992")]),
        ("zz", [("buzz", "1F41D"), ("fizz", "")]), ("qu", [("queen", "1F478"), ("quick", "")]),
        ("ch", [("chip", "1F35F"), ("chin", "")]), ("sh", [("ship", "1F6A2"), ("shell", "1F41A")]),
        ("th", [("thin", ""), ("three", "0033-FE0F-20E3")]), ("ng", [("ring", "1F48D"), ("king", "1F934")]),
        ("ai", [("rain", "1F327-FE0F"), ("snail", "1F40C")]), ("ee", [("bee", "1F41D"), ("tree", "1F333")]),
        ("igh", [("night", "1F303"), ("light", "1F4A1")]), ("oa", [("boat", "26F5"), ("goat", "1F410")]),
        ("oo", [("moon", "1F319"), ("book", "1F4D5")]), ("ar", [("car", "1F697"), ("star", "2B50")]),
        ("or", [("fork", "1F374"), ("horse", "1F40E")]), ("ur", [("turtle", "1F422"), ("purple", "1F7E3")]),
        ("ow", [("cow", "1F404"), ("owl", "1F989")]), ("oi", [("coin", "1FA99"), ("oil", "")]),
        ("ear", [("ear", "1F442"), ("hear", "")]), ("air", [("chair", "1FA91"), ("hair", "")]),
        ("er", [("letter", "2709-FE0F"), ("ladder", "1FA9C")]),
    ]),
    ("Phase 5", ["6-8", "9-12"], [
        ("ay", [("day", "1F31E"), ("play", "1F3AE")]), ("ou", [("cloud", "2601-FE0F"), ("mouse", "1F42D")]),
        ("ie", [("pie", "1F967"), ("tie", "1F454")]), ("ea", [("tea", "1F375"), ("sea", "1F30A")]),
        ("oy", [("boy", "1F466"), ("toy", "1F9F8")]), ("ir", [("bird", "1F426"), ("girl", "1F467")]),
        ("ue", [("blue", "1F535"), ("glue", "")]), ("aw", [("saw", "1FA9A"), ("paw", "1F43E")]),
        ("wh", [("whale", "1F433"), ("wheel", "1F6DE")]), ("ph", [("phone", "1F4F1"), ("photo", "1F4F7")]),
        ("ew", [("new", "1F195"), ("grew", "")]), ("oe", [("toe", "1F9B6"), ("goes", "")]),
        ("au", [("August", "1F4C5"), ("author", "")]), ("a_e", [("cake", "1F370"), ("snake", "1F40D")]),
        ("i_e", [("bike", "1F6B2"), ("kite", "1FA81")]), ("o_e", [("bone", "1F9B4"), ("home", "1F3E0")]),
        ("u_e", [("cube", "1F9CA"), ("flute", "1FA88")]),
    ]),
]

# Short words to blend sound by sound, with two look-alike words for "which word did you hear?".
BLEND = [
    ("cat", "cot", "cut"), ("dog", "dig", "dug"), ("pin", "pen", "pan"), ("sun", "sin", "son"), ("hat", "hot", "hit"),
    ("bed", "bad", "bid"), ("map", "mop", "mug"), ("bus", "bat", "bun"), ("fish", "dish", "wish"), ("ship", "shop", "chip"),
    ("rain", "ran", "rail"), ("boat", "bat", "bolt"), ("tree", "three", "free"), ("moon", "moan", "man"), ("car", "cat", "cart"),
    ("cow", "cot", "coat"), ("bee", "bed", "bay"), ("night", "net", "knot"), ("star", "stair", "stir"), ("book", "back", "beak"),
]

# Dolch sight words (public domain).
DOLCH = {
    "Pre-primer": "a and away big blue can come down find for funny go help here I in is it jump little look make me my not one play red run said see the three to two up we where yellow you",
    "Primer": "all am are at ate be black brown but came did do eat four get good have he into like must new no now on our out please pretty ran ride saw say she so soon that there they this too under want was well went what white who will with yes",
    "Grade 1": "after again an any as ask by could every fly from give going had has her him his how just know let live may of old once open over put round some stop take thank them then think walk were when",
    "Grade 2": "always around because been before best both buy call cold does don't fast first five found gave goes green its made many off or pull read right sing sit sleep tell their these those upon us use very wash which why wish work would write your",
}

# Everyday phrases a child uses at school and with friends. english, vietnamese, emoji, bands
PHRASES = [
    ("Hello!", "Xin chào!", "1F44B", ALL), ("Goodbye!", "Tạm biệt!", "1F44B", ALL), ("Good morning!", "Chào buổi sáng!", "1F305", ALL),
    ("Thank you!", "Cảm ơn!", "1F64F", ALL), ("You're welcome.", "Không có gì.", "1F642", ALL), ("Sorry!", "Xin lỗi!", "1F97A", ALL),
    ("My name is Bi.", "Tên mình là Bi.", "1F9D2", ALL), ("What's your name?", "Bạn tên là gì?", "2753", ALL),
    ("How are you?", "Bạn khoẻ không?", "1F642", ALL), ("I'm fine, thank you.", "Mình khoẻ, cảm ơn.", "1F600", ALL),
    ("How old are you?", "Bạn mấy tuổi?", "1F382", ALL), ("I'm six.", "Mình sáu tuổi.", "0036-FE0F-20E3", ALL),
    ("I like apples.", "Mình thích táo.", "1F34E", ALL), ("Let's play!", "Chơi đi!", "26BD", ALL),
    ("Can I have some water, please?", "Cho con xin chút nước ạ.", "1F4A7", OLDER), ("May I go to the toilet?", "Con đi vệ sinh được không ạ?", "1F6BD", OLDER),
    ("I don't understand.", "Con chưa hiểu.", "1F914", OLDER), ("Can you say it again, please?", "Cô nói lại được không ạ?", "1F501", OLDER),
    ("What's this?", "Đây là cái gì?", "2753", OLDER), ("It's a pencil.", "Đây là bút chì.", "270F-FE0F", OLDER),
    ("What's your favourite colour?", "Bạn thích màu gì nhất?", "1F3A8", OLDER), ("My favourite colour is blue.", "Mình thích màu xanh dương nhất.", "1F535", OLDER),
    ("Where do you live?", "Bạn sống ở đâu?", "1F3E0", ["9-12"]), ("I live in Hanoi.", "Mình sống ở Hà Nội.", "1F3D9-FE0F", ["9-12"]),
    ("Can I borrow your pen?", "Cho mình mượn bút được không?", "1F58A-FE0F", ["9-12"]), ("Can you help me, please?", "Bạn giúp mình được không?", "1F91D", ["9-12"]),
    ("I'm hungry.", "Mình đói.", "1F354", ["9-12"]), ("What time is it?", "Mấy giờ rồi?", "23F0", ["9-12"]),
    ("It's my turn.", "Đến lượt mình.", "1F3B2", ["9-12"]), ("Well done!", "Giỏi lắm!", "1F44F", ["9-12"]),
]

# Stickers a child collects, one per finished activity.
STICKERS = ("1F436 1F431 1F42D 1F439 1F430 1F98A 1F43B 1F43C 1F428 1F42F 1F981 1F42E 1F437 1F438 1F435 1F414 "
            "1F427 1F426 1F424 1F986 1F989 1F984 1F41D 1F98B 1F422 1F419 1F420 1F42C 1F433 1F996 1F995 1F992 "
            "1F993 1F418 1F99B 1F998 1F9A9 1F99C 1F9A5 1F994").split()

AVATARS = ("1F98A 1F43C 1F981 1F42F 1F438 1F984 1F427 1F428 1F430 1F436 1F431 1F996 1F419 1F98B 1F680 2B50").split()


def main():
    os.makedirs(OUT, exist_ok=True)
    words = [dict(id=i, titleVi=t, icon=c, bands=b, words=[dict(en=e, vi=v, emoji=m) for e, v, m in ws]) for i, t, c, b, ws in WORDS]
    rhymes = [dict(id=f"r{n + 1:02d}", title=t, icon=c, bands=b, lines=ls) for n, (t, c, b, ls) in enumerate(RHYMES)]
    phonics = [dict(phase=p, bands=b, sounds=[dict(grapheme=g, examples=[dict(word=w, emoji=m) for w, m in ex]) for g, ex in s]) for p, b, s in PHONICS]
    out = {
        "words": words,
        "rhymes": rhymes,
        "phonics": phonics,
        "blend": [list(t) for t in BLEND],
        "sight": [dict(list=k, words=v.split()) for k, v in DOLCH.items()],
        "phrases": [dict(en=e, vi=v, emoji=m, bands=b) for e, v, m, b in PHRASES],
        "stickers": STICKERS,
        "avatars": AVATARS,
    }
    json.dump(out, open(os.path.join(OUT, "kids.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print("topics", len(words), "words", sum(len(t["words"]) for t in words), "rhymes", len(rhymes),
          "sounds", sum(len(p["sounds"]) for p in phonics), "sight", sum(len(v.split()) for v in DOLCH.values()),
          "phrases", len(PHRASES))


if __name__ == "__main__":
    main()
