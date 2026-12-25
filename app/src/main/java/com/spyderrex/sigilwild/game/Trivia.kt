package com.spyderrex.sigilwild.game

/** Things worth knowing. Each line: how hard (1 to 3), the question, the right answer, three wrong ones, and sometimes a word more. */
object Trivia {
    val science = """
1|What gas do plants take in from the air to make their food?|Carbon dioxide|Oxygen|Nitrogen|Helium
1|How many legs does a spider have?|Eight|Six|Ten|Twelve
1|What is the largest animal that has ever lived, as far as anyone knows?|The blue whale|The African elephant|The giant squid|The polar bear
1|At sea level, at what temperature does water boil?|100 °C (212 °F)|90 °C (194 °F)|120 °C (248 °F)|80 °C (176 °F)
1|What do bees collect from flowers to make honey?|Nectar|Sap|Dew|Resin
1|Which part of a plant usually takes up water from the soil?|The roots|The petals|The leaves|The stem tip
1|What is frozen water called?|Ice|Steam|Frost glass|Slush
1|Which of these is not a mammal?|A penguin|A bat|A dolphin|A mouse|A penguin is a bird, even if it swims better than it flies.
1|How many bones does a grown human usually have?|206|106|306|412|Babies have more: some of them join together as you grow.
1|What force pulls a dropped stone to the ground?|Gravity|Magnetism|Friction|Static
2|What is the hardest natural substance commonly known?|Diamond|Quartz|Iron|Marble
2|What is the chemical symbol for gold?|Au|Gd|Go|Ag|From the Latin aurum. Ag is silver.
2|What is the chemical symbol for iron?|Fe|Ir|In|Fr
2|Which gas makes up most of the air you breathe?|Nitrogen|Oxygen|Carbon dioxide|Argon|About 78 parts in a hundred.
2|What does a caterpillar become inside its chrysalis?|A butterfly or moth|A beetle|A dragonfly|A wasp
2|How many hearts does an octopus have?|Three|One|Two|Eight
2|What part of the blood carries oxygen around the body?|Red blood cells|White blood cells|Platelets|Plasma proteins
2|Which animal is the fastest over a short run on land?|The cheetah|The lion|The horse|The greyhound
2|What is a group of wolves called?|A pack|A herd|A flock|A pod
2|What is the center of an atom called?|The nucleus|The shell|The core ring|The orbit
2|Which particles in an atom carry a negative charge?|Electrons|Protons|Neutrons|Photons
2|What kind of animal is a Komodo dragon?|A lizard|A snake|A crocodile|A bird
2|What do we call an animal that eats both plants and meat?|An omnivore|A herbivore|A carnivore|An insectivore
2|What is the only bird that can fly backward for any distance?|The hummingbird|The swift|The kingfisher|The owl
2|Sound travels fastest through which of these?|Steel|Air|Water|Empty space|In empty space there's no sound at all.
2|What is the process by which a liquid turns to vapor?|Evaporation|Condensation|Sublimation|Freezing
2|Which organ in the body makes insulin?|The pancreas|The liver|The kidney|The spleen
2|What tree does an acorn grow into?|An oak|A beech|A chestnut|A maple
2|What kind of rock is made when lava cools?|Igneous|Sedimentary|Metamorphic|Chalk
2|Marble is formed from which rock, under heat and pressure?|Limestone|Granite|Sandstone|Slate
3|What is the most common element in the universe?|Hydrogen|Oxygen|Carbon|Iron
3|Which metal is liquid at ordinary room temperature?|Mercury|Lead|Tin|Zinc
3|What is the powerhouse of the cell, where most of its usable energy is made?|The mitochondrion|The ribosome|The nucleus|The vacuole
3|How many chambers does a human heart have?|Four|Two|Three|Six
3|What does the pH scale measure?|How acidic something is|How heavy something is|How bright something is|How hot something is
3|What is the pH of pure water?|7|1|10|14
3|A shark's skeleton is made mostly of what?|Cartilage|Bone|Shell|Horn
3|What is the study of mushrooms and other fungi called?|Mycology|Botany|Entomology|Ornithology
3|What is the study of insects called?|Entomology|Etymology|Ecology|Herpetology|Etymology is the study of where words come from.
3|What is the name for an animal that is active at dawn and dusk?|Crepuscular|Nocturnal|Diurnal|Dormant
3|Which scientist set out the three laws of motion?|Isaac Newton|Galileo Galilei|Albert Einstein|Niels Bohr
3|What unit is used to measure electrical resistance?|The ohm|The volt|The ampere|The watt
3|What is the largest organ of the human body?|The skin|The liver|The lungs|The brain
3|What is the lightest element?|Hydrogen|Helium|Lithium|Neon
3|Who arranged the elements into the periodic table we know, in 1869?|Dmitri Mendeleev|Marie Curie|Antoine Lavoisier|John Dalton
3|What gives red blood its color?|Iron in hemoglobin|Copper in plasma|Carbon in cells|Salt in water
3|Which of these animals can change sex during its life?|The clownfish|The eagle|The wolf|The gecko
3|What do you call a substance that speeds up a reaction without being used up?|A catalyst|A solvent|An isotope|A reagent
""".trim()
    val space = """
1|Which planet is closest to the Sun?|Mercury|Venus|Earth|Mars
1|Which planet is known as the Red Planet?|Mars|Jupiter|Venus|Saturn
1|What do we call the path one body takes around another in space?|An orbit|A comet|A crater|An eclipse
1|What is the closest star to Earth?|The Sun|Sirius|Polaris|Proxima Centauri
1|How many planets go around the Sun?|Eight|Seven|Nine|Ten|Pluto has been called a dwarf planet since 2006.
1|About how long does Earth take to go once around the Sun?|One year|One day|One month|Ten years
1|What goes around the Earth and lights the night?|The Moon|Mars|A comet|The North Star
2|Which is the largest planet in our solar system?|Jupiter|Saturn|Neptune|Earth
2|What is the name of our galaxy?|The Milky Way|Andromeda|The Whirlpool|The Sombrero
2|Who was the first person to walk on the Moon?|Neil Armstrong|Buzz Aldrin|Yuri Gagarin|John Glenn
2|Who was the first person to travel into space?|Yuri Gagarin|Alan Shepard|Neil Armstrong|Valentina Tereshkova
2|In what year did people first land on the Moon?|1969|1959|1975|1981
2|Which planet has the most striking rings?|Saturn|Mars|Venus|Mercury
2|What causes the tides, more than anything else?|The Moon's gravity|The wind|The spin of the sea|Whales
2|What is a shooting star, really?|A bit of rock burning up in the air|A star falling|A distant planet|A passing comet's tail
2|About how long does sunlight take to reach Earth?|8 minutes|8 seconds|8 hours|8 days
2|What happens when the Moon passes between the Sun and the Earth?|A solar eclipse|A lunar eclipse|A new year|A meteor shower
2|Which planet spins on its side, tipped right over?|Uranus|Mars|Mercury|Jupiter
2|What is the Great Red Spot?|A storm on Jupiter|A crater on Mars|A volcano on Venus|A sea on Titan
3|Which planet is the hottest, on average?|Venus|Mercury|Mars|Jupiter|Its thick air holds the heat in, even though Mercury is nearer the Sun.
3|What is the largest moon of Saturn?|Titan|Europa|Ganymede|Triton
3|Which is the largest moon in our solar system?|Ganymede|Titan|The Moon|Io
3|What is the name of the boundary around a black hole from which nothing returns?|The event horizon|The corona|The singular ring|The heliopause
3|Who first saw four moons of Jupiter through a telescope, in 1610?|Galileo Galilei|Johannes Kepler|Isaac Newton|Edwin Hubble
3|Who worked out that the planets go round in ellipses?|Johannes Kepler|Ptolemy|Tycho Brahe|Copernicus
3|What is a light-year a measure of?|Distance|Time|Brightness|Speed
3|What sort of star will our Sun become when it swells up in old age?|A red giant|A black hole|A neutron star|A blue giant
3|What is the tallest volcano known in the solar system?|Olympus Mons, on Mars|Mauna Kea, on Earth|Maxwell Montes, on Venus|Loki, on Io
3|Which planet was found by mathematics before anyone knew they had seen it?|Neptune|Saturn|Mercury|Mars
3|What was the first artificial satellite?|Sputnik 1|Explorer 1|Voyager 1|Telstar
3|Which spacecraft, launched in 1977, is the farthest human-made thing from Earth?|Voyager 1|Pioneer 10|New Horizons|Cassini
3|In which constellation is the North Star?|Ursa Minor, the Little Bear|Orion|Cassiopeia|Leo
3|What are the bright bands of colored light near Earth's poles called?|Auroras|Halos|Nebulas|Mirages
""".trim()
    val lands = """
1|Which is the largest ocean on Earth?|The Pacific|The Atlantic|The Indian|The Arctic
1|On which continent is Egypt?|Africa|Asia|Europe|South America
1|How many continents are usually counted?|Seven|Five|Six|Nine
1|Which way does a compass needle point?|North|East|South|West
1|What is the capital of France?|Paris|Lyon|Rome|Madrid
1|What is the capital of Japan?|Tokyo|Kyoto|Osaka|Beijing
1|Which country is shaped like a boot?|Italy|Greece|Spain|Norway
2|What is the highest mountain above sea level?|Mount Everest|K2|Kilimanjaro|Denali
2|Which is the largest country by area?|Russia|Canada|China|Brazil
2|What is the capital of Australia?|Canberra|Sydney|Melbourne|Perth
2|What is the capital of Canada?|Ottawa|Toronto|Montreal|Vancouver
2|Which river runs through London?|The Thames|The Seine|The Rhine|The Severn
2|On which continent is the Sahara Desert?|Africa|Asia|Australia|South America
2|Which country is home to the kangaroo?|Australia|South Africa|Brazil|India
2|What is the smallest continent?|Australia|Europe|Antarctica|South America
2|Which is the smallest country in the world?|Vatican City|Monaco|Malta|San Marino
2|In which country is Machu Picchu?|Peru|Mexico|Bolivia|Chile
2|Which country gave the Statue of Liberty to the United States?|France|Britain|Spain|Italy
2|What is the capital of Egypt?|Cairo|Alexandria|Luxor|Khartoum
2|Which US state is the largest by area?|Alaska|Texas|California|Montana
2|Through which mountains does the border of Nepal and China run?|The Himalayas|The Alps|The Andes|The Urals
2|What is the capital of Spain?|Madrid|Barcelona|Seville|Lisbon
3|What is the capital of New Zealand?|Wellington|Auckland|Christchurch|Dunedin
3|What is the capital of Turkey?|Ankara|Istanbul|Izmir|Antalya
3|What is the capital of Brazil?|Brasília|Rio de Janeiro|São Paulo|Salvador
3|Which is the deepest lake in the world?|Lake Baikal|Lake Superior|Lake Victoria|Loch Ness
3|What is the deepest known part of the ocean?|The Mariana Trench|The Puerto Rico Trench|The Java Trench|The Tonga Trench
3|Which strait separates Europe from Africa at its narrowest?|The Strait of Gibraltar|The Bosporus|The Strait of Hormuz|The Strait of Dover
3|Which imaginary line runs around the middle of the Earth?|The Equator|The Prime Meridian|The Tropic of Cancer|The Arctic Circle
3|On which island is the city of Reykjavik?|Iceland|Ireland|Greenland|Svalbard
3|Which African country was never colonized for long, and beat Italy at Adwa in 1896?|Ethiopia|Ghana|Kenya|Nigeria
3|Which is the longest mountain range on land?|The Andes|The Rockies|The Himalayas|The Great Dividing Range
3|Which country has the most natural lakes?|Canada|Finland|Russia|Sweden
3|Which desert is the largest in the world, counting cold ones?|Antarctica|The Sahara|The Gobi|The Arabian|A desert is a place with very little rain or snow.
""".trim()
    val past = """
1|Who built the great pyramids at Giza?|The ancient Egyptians|The Romans|The Vikings|The Aztecs
1|What did knights wear to protect themselves?|Armor|Silk|Feathers|Paper
1|Which people sailed longships and came from Scandinavia?|The Vikings|The Romans|The Spartans|The Mongols
1|Who was the first president of the United States?|George Washington|Thomas Jefferson|Abraham Lincoln|John Adams
2|Which wall was built along northern China over many centuries?|The Great Wall|Hadrian's Wall|The Western Wall|The Aurelian Wall
2|What was the Rosetta Stone the key to reading?|Egyptian hieroglyphs|Norse runes|Mayan glyphs|Linear A
2|Which city was buried by Mount Vesuvius in the year 79?|Pompeii|Athens|Carthage|Troy
2|Who painted the Mona Lisa?|Leonardo da Vinci|Michelangelo|Raphael|Rembrandt
2|In which country did the Olympic Games begin?|Greece|Italy|Egypt|Turkey
2|Which ship sank on its first voyage in April 1912?|The Titanic|The Lusitania|The Mary Rose|The Bismarck
2|Who developed a printing press with movable type in Europe around 1450?|Johannes Gutenberg|Leonardo da Vinci|William Caxton|Martin Luther
2|Which queen of Egypt was close to both Julius Caesar and Mark Antony?|Cleopatra|Nefertiti|Hatshepsut|Boudica
2|Which brothers made the first powered airplane flight, in 1903?|The Wrights|The Montgolfiers|The Grimms|The Lumières
2|What was the name of the trade road between China and the Mediterranean?|The Silk Road|The Spice Way|The Amber Road|The Salt Road
2|Which empire was ruled by Genghis Khan?|The Mongol Empire|The Ottoman Empire|The Persian Empire|The Roman Empire
2|Who wrote the Declaration of Independence's first draft?|Thomas Jefferson|Benjamin Franklin|John Hancock|James Madison
2|Which US president issued the Emancipation Proclamation?|Abraham Lincoln|Andrew Jackson|Ulysses S. Grant|Thomas Jefferson
3|In what year did the Berlin Wall come down?|1989|1979|1991|1961
3|Which civilization built Machu Picchu?|The Inca|The Maya|The Aztec|The Olmec
3|Who was the first emperor of Rome?|Augustus|Julius Caesar|Nero|Hadrian
3|What document did King John of England seal in 1215?|Magna Carta|The Domesday Book|The Bill of Rights|The Treaty of Paris
3|Which conqueror began as king of Macedon and reached India before he died at 32?|Alexander the Great|Philip II|Hannibal|Darius
3|Which general crossed the Alps with elephants?|Hannibal|Scipio|Spartacus|Pyrrhus
3|What was the capital of the Aztec empire?|Tenochtitlan|Cusco|Tikal|Chichen Itza
3|Which plague swept Europe from 1347?|The Black Death|Smallpox|Cholera|Yellow fever
3|Who was the first woman to win a Nobel Prize?|Marie Curie|Rosalind Franklin|Ada Lovelace|Dorothy Hodgkin
3|Who is often called the first computer programmer?|Ada Lovelace|Grace Hopper|Charles Babbage|Alan Turing
3|Which ancient wonder stood at Alexandria to guide ships?|A lighthouse|A colossus|A hanging garden|A temple
3|Which Greek mathematician is said to have shouted "Eureka!" in the bath?|Archimedes|Euclid|Pythagoras|Thales
3|Which city was called Constantinople?|Istanbul|Athens|Baghdad|Alexandria
3|Which queen led a revolt of the Britons against Rome around the year 60?|Boudica|Guinevere|Matilda|Eleanor
""".trim()
    val books = """
1|How many letters are in the English alphabet?|26|24|28|30
1|What do you call the person who writes a book?|An author|An editor|A reader|A binder
1|Who wrote Romeo and Juliet?|William Shakespeare|Charles Dickens|Jane Austen|John Milton
1|What is the opposite of "ancient"?|Modern|Old|Broken|Quiet
1|How many strings does a violin have?|Four|Five|Six|Eight
2|Who wrote Frankenstein?|Mary Shelley|Bram Stoker|Edgar Allan Poe|Emily Brontë
2|Who wrote Dracula?|Bram Stoker|Mary Shelley|Robert Louis Stevenson|H. G. Wells
2|Which detective lives at 221B Baker Street?|Sherlock Holmes|Hercule Poirot|Miss Marple|Father Brown
2|Who wrote The Time Machine?|H. G. Wells|Jules Verne|Isaac Asimov|Ray Bradbury
2|What is a word that means the same as another word?|A synonym|An antonym|A homonym|An acronym
2|What is a word that reads the same backward and forward?|A palindrome|An anagram|A pun|A proverb
2|How many lines does a sonnet have?|14|10|12|16
2|How many syllables are there in a haiku, as it's usually counted in English?|17|12|15|21
2|Who wrote Alice's Adventures in Wonderland?|Lewis Carroll|J. M. Barrie|Edward Lear|Beatrix Potter
2|In Greek myth, who flew too close to the sun?|Icarus|Perseus|Orpheus|Achilles
2|In Greek myth, what did Medusa have instead of hair?|Snakes|Flames|Vines|Feathers
2|In Norse myth, what is the name of Thor's hammer?|Mjölnir|Gungnir|Excalibur|Gram
2|What was King Arthur's sword called?|Excalibur|Durendal|Gungnir|Sting
2|Which composer kept writing music after he had gone deaf?|Ludwig van Beethoven|Wolfgang Amadeus Mozart|Johann Sebastian Bach|Frédéric Chopin
2|Which of these is a woodwind instrument?|The clarinet|The trumpet|The cello|The harp
2|What do you call a tale in which animals teach a lesson?|A fable|An epic|A ballad|A satire
2|How many keys does a standard piano have?|88|76|92|64
3|Who wrote the Divine Comedy?|Dante Alighieri|Petrarch|Virgil|Boccaccio
3|Which epic tells of Odysseus's long way home?|The Odyssey|The Iliad|The Aeneid|Beowulf
3|In which epic does the hero fight Grendel?|Beowulf|The Song of Roland|The Odyssey|Gilgamesh
3|Who wrote Don Quixote?|Miguel de Cervantes|Lope de Vega|Dante Alighieri|Victor Hugo
3|What is the oldest long story we still have, about a king of Uruk?|The Epic of Gilgamesh|The Iliad|The Book of Kells|The Ramayana
3|In Norse myth, what is the world tree called?|Yggdrasil|Bifrost|Valhalla|Midgard
3|Who wrote Paradise Lost?|John Milton|William Blake|John Donne|Alexander Pope
3|In Egyptian myth, which god has the head of a jackal?|Anubis|Horus|Thoth|Ra
3|Who wrote Moby-Dick?|Herman Melville|Nathaniel Hawthorne|Mark Twain|Jack London
3|What is it called when words close together begin with the same sound?|Alliteration|Onomatopoeia|Metaphor|Irony
3|In Greek myth, who ferries the dead across the river?|Charon|Hermes|Cerberus|Hades
3|Which river in Greek myth makes the dead forget?|The Lethe|The Styx|The Acheron|The Nile
""".trim()

    /** Riddles: how hard, what it says, and what it is. Wrong answers come from the other riddles. */
    val riddles = """
1|I have hands, and I can't clap.|A clock
1|The more you take, the more you leave behind.|Footsteps
1|I'm full of holes, and I still hold water.|A sponge
1|I have a neck and no head, and two arms and no hands.|A shirt
1|I go up when the rain comes down.|An umbrella
1|I have teeth, and I never bite.|A comb
1|What gets wetter the more it dries?|A towel
1|I have one eye, and I can't see.|A needle
1|You can catch me, but you can't throw me.|A cold
1|I follow you all day, and leave when the lamp goes out.|Your shadow
1|I'm yours, but other people use me more than you do.|Your name
1|I have a bed, and I never sleep. I have a mouth, and I never speak.|A river
2|I have cities and no houses, forests and no trees, rivers and no water.|A map
2|Feed me and I live. Give me a drink and I die.|Fire
2|I speak without a mouth, and hear without ears. I've no body, and I come alive on the hills.|An echo
2|The more of me there is, the less you see.|Darkness
2|I'm light as a feather, and the strongest person alive can't hold me for long.|Your breath
2|I have keys and open no locks. I have a bench, and nobody naps on it.|A piano
2|Break me before you use me.|An egg
2|I fly without wings. I cry without eyes. Wherever I go, darkness follows.|A cloud
2|I'm taken from a mine and shut up in wood, and I'm never let out, and nearly everybody uses me.|Pencil lead
2|I'm always coming, and I never arrive.|Tomorrow
2|The person who makes me sells me. The person who buys me never uses me. The person who uses me never knows.|A coffin
2|I have branches and no fruit, no trunk, and no leaves.|A bank
2|You'll find me once in a minute, twice in a moment, and never in a thousand years.|The letter M
2|I start as an L and turn into a D, and then I'm nothing at all, and then I start again.|The moon
2|I run all round the field, and I never move.|A fence
2|Say my name, and I'm gone.|Silence
2|I'm tall when I'm young and short when I'm old.|A candle
2|I go through towns and over hills, and I never move.|A road
3|I can fill a room, and take up no space.|Light
3|I'm lighter than what I'm made of, and more of me is hidden than is seen.|An iceberg
3|The one who has me doesn't always know it. The one who knows me doesn't want me. The one who shares me hasn't got me.|A secret
3|I build bridges of silver, and crowns of gold. Nobody pays me, and nobody can hire me.|Frost
3|I was your age tomorrow's yesterday. I've been everywhere, and I can never come back.|Today
3|I have a spine and no bones, leaves and no branches, and I'll tell you everything I know if you open me.|A book
3|I eat everything: birds, beasts, trees, flowers. I gnaw iron, and I bring down mountains.|Time
3|I've no legs, and I dance. I've no lungs, and I need air. I've no mouth, and I'm always hungry.|A flame
3|I give you what you gave me, turned round, and I never keep a thing.|A mirror
3|You throw away the outside, cook the inside, eat the outside, and throw away the inside.|Corn on the cob
3|There's a house with no doors. You go in blind, and you come out seeing.|A school
3|I'm the beginning of eternity, the end of time and space, the beginning of every end, and the end of every place.|The letter E
3|I weigh nothing. You can still see me. Put me in a bucket and it gets lighter.|A hole
3|What can you keep after giving it to somebody?|Your word
3|Two bodies I have, though both joined in one. The stiller I stand, the quicker I run.|An hourglass
3|I turn my head, and you may go where you want. I turn it again, and you'll stay till you rot.|A key
""".trim()

    /** Words with their letters shaken up, and a nudge. */
    val words = """
1|RIVER|It knows the way to the sea
1|STONE|Patient, and heavy
1|FLAME|It dances for its supper
1|HONEY|Bees make it, bears take it
1|CLOUD|A sheep nobody owns
1|BREAD|It rises before you do
1|TRAIN|It never leaves the line
1|TOWER|Tall, and a bit proud of it
1|GHOST|Here, and not here
1|STORM|The sky in a temper
2|LANTERN|A small sun with a handle
2|HARVEST|Autumn's good news
2|COMPASS|It's never lost
2|DRAGON|It sleeps on gold
2|WINTER|The long quiet
2|BRIDGE|It stands in the river and never gets wet, mostly
2|MARKET|Everything has a price here
2|SHADOW|It copies you all day
2|FOREST|You can't see it for something
2|CASTLE|Every king wants one
2|MIRROR|It's always looking at you
2|THUNDER|Late to every flash
2|CRYSTAL|It grew in the dark
2|JOURNEY|It starts with one step
2|WHISPER|A word in its slippers
2|ORCHARD|Trees with good manners
2|VILLAGE|Everyone knows your business
2|FEATHER|A bird's loose change
3|ASTRONOMER|Awake when it's dark, and looking up
3|LABYRINTH|Easy to get into
3|LIGHTHOUSE|It winks at sailors
3|CARTOGRAPHER|Draws where you're going
3|ALCHEMIST|Wants lead to be something else
3|TELESCOPE|A long way of looking
3|WATERFALL|A river that wasn't looking
3|MIDNIGHT|Both today and tomorrow
3|HORIZON|You can walk to it forever
3|AVALANCHE|The mountain changes its mind
3|BLACKSMITH|Argues with iron, and wins
3|CARAVAN|A road with camels on it
3|SCARECROW|Outstanding in his field
3|ECLIPSE|The Moon steps in front
3|METROPOLIS|What a village dreams of
3|WANDERER|Not lost at all
""".trim()
}
