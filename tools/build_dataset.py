#!/usr/bin/env python3
"""
Builds data/study_spaces.json for CHUPA.

  base    = data/study_spaces.base.json   (the original 16 hand-made records, never edited)
  new     = the table below                (added spots)
  google  = data/google_enrichment.json    (optional; written by tools/enrich_from_google.py)

Run from the project root:   python tools/build_dataset.py
Every record is checked against the same rules as StudySpot / DailyHours in the Java loader,
because a record that fails there is silently skipped (and a test requires zero warnings).

Extra (v2) fields such as category, accessPolicy, audience, nearbyFood are ignored by the current
Java model (@JsonIgnoreProperties(ignoreUnknown = true)), so adding them cannot break the app.
"""
import csv, json, math, pathlib, re, sys
from datetime import time

ROOT = pathlib.Path(__file__).resolve().parent.parent
DAYS = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"]

# ---------------------------------------------------------------- hours helpers
def H(o, c): return {"closed": False, "opens": o, "closes": c}
CL = {"closed": True}
def week(mf, sat, sun): return {d: (mf if i < 5 else sat if i == 5 else sun) for i, d in enumerate(DAYS)}
def week7(*days): return dict(zip(DAYS, days))

LIB       = week(H("07:30", "22:00"), H("09:00", "21:00"), H("09:00", "21:00"))
LIB_SMALL = week(H("09:00", "17:00"), CL, CL)
ACAD      = week(H("07:30", "20:00"), H("08:00", "18:00"), CL)
ENGH      = week(H("07:30", "20:00"), H("08:00", "18:00"), H("08:00", "18:00"))   # EDC published hours
LAWH      = week7(*[H("07:30", "21:00")] * 4, H("07:30", "20:00"), H("07:30", "18:00"), H("10:00", "18:00"))  # Allard Hall page
ALWAYS    = week(H("00:00", "23:59"), H("00:00", "23:59"), H("00:00", "23:59"))   # 24:00 is not valid in DailyHours

# ---------------------------------------------------------------- coordinate clusters (APPROX, +-100-150 m)
IKB, KOERNER, BUCH, ANGUS = (49.2677, -123.2527), (49.2666, -123.2552), (49.2697, -123.2546), (49.2649, -123.2534)
WOOD, NEST, ENG, CS, LAW  = (49.2646, -123.2459), (49.2669, -123.2493), (49.2621, -123.2494), (49.2611, -123.2488), (49.2701, -123.2528)
def near(c, dlat=0.0, dlng=0.0): return (round(c[0] + dlat, 4), round(c[1] + dlng, 4))

# ---------------------------------------------------------------- v2 overlay for the original 16 records
# id: (buildingCode, category, accessPolicy, audience, features, onSiteFood)
OVERLAY = {
 "ikb-main-floor":      ("IBLC","LIBRARY","UBC_COMMUNITY",[],["GROUP_ROOMS_BOOKABLE","CAFE_ON_SITE","24_7_IN_EXAM_PERIOD"],["Ike's Cafe"]),
 "ikb-reading-room":    ("IBLC","LIBRARY","UBC_COMMUNITY",[],["QUIET_ZONE","NATURAL_LIGHT"],["Ike's Cafe"]),
 "koerner-quiet":       ("KOER","LIBRARY","UBC_COMMUNITY",["ARTS"],["QUIET_ZONE","PRINTING"],[]),
 "koerner-group":       ("KOER","LIBRARY","UBC_COMMUNITY",["ARTS"],["GROUP_ROOMS_BOOKABLE","PRINTING"],[]),
 "nest-study":          ("NEST","STUDENT_UNION","OPEN",[],["FOOD_NEARBY","BUSY_SOCIAL_HUB"],["Blue Chip Cafe"]),
 "nest-pit":            ("NEST","STUDENT_UNION","OPEN",[],["FOOD_NEARBY","BUSY_SOCIAL_HUB"],["Blue Chip Cafe"]),
 "woodward-main":       ("WOOD","LIBRARY","UBC_COMMUNITY",["MEDICINE","SCIENCE"],["QUIET_ZONE","PRINTING"],[]),
 "woodward-group":      ("WOOD","LIBRARY","UBC_COMMUNITY",["MEDICINE","SCIENCE"],["GROUP_ROOMS_BOOKABLE"],[]),
 "chapman-lc":          ("IBLC","LEARNING_COMMONS","UBC_COMMUNITY",[],["TUTORING_NEARBY","GROUP_ROOMS_BOOKABLE"],["Ike's Cafe"]),
 "henry-angus-atrium":  ("ANGU","ACADEMIC_LOUNGE","OPEN",["COMMERCE"],["CAFE_ON_SITE","NATURAL_LIGHT"],["Loafe Cafe - Sauder"]),
 "life-building-lounge":("LIFE","ACADEMIC_LOUNGE","UBC_COMMUNITY",[],[],[]),
 "macleod-lounge":      ("MCLD","ACADEMIC_LOUNGE","UBC_COMMUNITY",["ENGINEERING"],[],[]),
 "icics-commons":       ("ICCS","ACADEMIC_LOUNGE","UBC_COMMUNITY",["COMPUTER_SCIENCE","ENGINEERING"],[],[]),
 "sauder-commons":      ("ANGU","LEARNING_COMMONS","UBC_COMMUNITY",["COMMERCE"],["GROUP_ROOMS_BOOKABLE"],["Loafe Cafe - Sauder"]),
 "buchanan-lounge":     ("BUCH","ACADEMIC_LOUNGE","UBC_COMMUNITY",["ARTS"],[],["Stir It Up Cafe"]),
 "kaiser-lounge":       ("KAIS","ACADEMIC_LOUNGE","UBC_COMMUNITY",["ENGINEERING"],[],[]),
}

# ---------------------------------------------------------------- new spots
# Each row: id, name, building, code, category, access, audience, coords|None, hours, noise, crowding,
#           outlets, group, individual, accessible, features, description, confidence
# confidence: SOURCED = hours/facts come from a UBC page or the team's notes; ESTIMATED = needs a walk-through.
NEW = []
def add(id, name, building, code, cat, access, aud, coords, hours, noise, crowd, outlets, group, indiv, acc, feat, desc, conf="ESTIMATED", **extra):
    NEW.append(dict(id=id, name=name, building=building, code=code, cat=cat, access=access, aud=aud, coords=coords,
                    hours=hours, noise=noise, crowd=crowd, outlets=outlets, group=group, indiv=indiv, acc=acc,
                    feat=feat, desc=desc, conf=conf, extra=extra))

# --- libraries & learning commons
add("ikb-maa-library","Music, Art & Architecture Library (IKB)","Irving K. Barber Learning Centre","IBLC","LIBRARY","UBC_COMMUNITY",["ARTS"],near(IKB,0.0001,0.0001),LIB,"QUIET","MODERATE",True,False,True,True,["QUIET_ZONE","PRINTING"],"Branch library for music, art and architecture inside IKB.",address="1961 East Mall")
add("ikb-rare-books","Rare Books & Special Collections / University Archives","Irving K. Barber Learning Centre","IBLC","ARCHIVE","UBC_COMMUNITY",[],near(IKB,-0.0001,0.0001),LIB_SMALL,"QUIET","LOW",False,False,True,True,["QUIET_ZONE","SUPERVISED_READING_ROOM"],"Archival reading room. Materials are used on site, access may need an appointment.",address="1961 East Mall")
add("allard-law-library","Allard Law Library","Allard Hall","ALRD","LIBRARY","UBC_COMMUNITY",["LAW"],near(LAW,0.0,0.0001),LAWH,"QUIET","MODERATE",True,True,True,True,["QUIET_ZONE","GROUP_ROOMS_BOOKABLE","AFTER_HOURS_UBCCARD"],"Law library inside Peter A. Allard School of Law. Holidays follow the Law Library hours.","SOURCED",address="1822 East Mall")
add("allard-hall-atrium","Allard Hall - Atrium & Student Commons","Allard Hall","ALRD","ACADEMIC_LOUNGE","UBC_COMMUNITY",["LAW"],LAW,LAWH,"MODERATE","MODERATE",True,True,True,True,["AFTER_HOURS_UBCCARD","NATURAL_LIGHT"],"Open common areas in Allard Hall. After 5 pm and on weekends entry is by UBCcard at the main entrances.","SOURCED",address="1822 East Mall")
add("david-lam-library","David Lam Management Research Library","David Lam Management Research Centre","DLAM","LIBRARY","UBC_COMMUNITY",["COMMERCE"],near(ANGUS,0.0006,-0.0002),LIB,"QUIET","MODERATE",True,True,True,True,["QUIET_ZONE","GROUP_ROOMS_BOOKABLE"],"Business and commerce collection used heavily by Sauder students.",address="2033 Main Mall")
add("asian-library","Asian Library","Asian Centre","ACEN","LIBRARY","UBC_COMMUNITY",["ARTS"],None,LIB_SMALL,"QUIET","LOW",True,False,True,False,["QUIET_ZONE"],"Specialist library for Asian languages, literature and culture.",address="1871 West Mall")
add("xwi7xwa-library","X\u0331wi7x\u0331wa Library","First Nations House of Learning","XWI","LIBRARY","UBC_COMMUNITY",[],None,LIB_SMALL,"QUIET","LOW",True,True,True,False,["QUIET_ZONE","INDIGENOUS_COLLECTION"],"Library for Indigenous scholarship and collections.",address="1985 West Mall")
add("education-library","Education Library","Neville Scarfe","SCRF","LIBRARY","UBC_COMMUNITY",["EDUCATION"],None,LIB,"QUIET","LOW",True,True,True,True,["QUIET_ZONE","GROUP_ROOMS_BOOKABLE"],"Library branch inside the Neville Scarfe building.",address="2125 Main Mall")
add("parc-library","Library PARC @ UBC","Library PARC","PARC","LIBRARY","UBC_COMMUNITY",[],None,LIB_SMALL,"QUIET","LOW",True,False,True,False,["QUIET_ZONE","OFF_THE_BEATEN_PATH"],"Off-centre library and storage site. Usually very quiet.",address="6049 Nurseries Road")
add("irc-lounge","P.A. Woodward Instructional Resources Centre (IRC)","P.A. Woodward IRC","IRC","ACADEMIC_LOUNGE","UBC_COMMUNITY",["MEDICINE","SCIENCE"],near(WOOD,-0.0003,0.0004),ACAD,"MODERATE","MODERATE",True,True,True,True,["LECTURE_HALL_CLUSTER"],"Lecture-hall building next to Woodward Library, with hallway and lounge seating.",address="2194 Health Sciences Mall")

# --- academic building lounges (from the team's list)
add("arts-student-centre","Arts Student Centre","Buchanan","BUCH","ACADEMIC_LOUNGE","UBC_COMMUNITY",["ARTS"],near(BUCH,0.0001,-0.0002),ACAD,"MODERATE","MODERATE",True,True,True,True,["ARTS_STUDENTS_SPACE"],"Arts students' hub in the Buchanan complex.",address="1866 Main Mall")
add("math-building-lounge","Mathematics Building - Study Area","Mathematics","MATH","ACADEMIC_LOUNGE","UBC_COMMUNITY",["SCIENCE"],None,ACAD,"MODERATE","MODERATE",True,True,True,False,["WHITEBOARDS_LIKELY"],"Hallway and common seating in Math. Popular with math and stats students.",address="1984 Mathematics Road")
add("math-annex-lounge","Mathematics Annex - Study Area","Mathematics Annex","MATX","ACADEMIC_LOUNGE","UBC_COMMUNITY",["SCIENCE"],None,ACAD,"MODERATE","LOW",True,True,True,False,[],"Smaller annex next to Math.",address="1986 Mathematics Road")
add("geography-lounge","Geography Building - Study Area","Geography","GEOG","ACADEMIC_LOUNGE","UBC_COMMUNITY",["ARTS","SCIENCE"],None,ACAD,"MODERATE","LOW",True,True,True,False,[],"Common seating in the Geography building.",address="1984 West Mall")
add("hennings-lounge","Hennings Building - Study Area","Hennings","HENN","ACADEMIC_LOUNGE","UBC_COMMUNITY",["SCIENCE"],None,ACAD,"MODERATE","MODERATE",True,True,True,False,["WHITEBOARDS_LIKELY"],"Physics and astronomy building with hallway seating.",address="6224 Agricultural Road")
add("hebb-lounge","Hebb Building - Study Area","Hebb","HEBB","ACADEMIC_LOUNGE","UBC_COMMUNITY",["SCIENCE"],None,ACAD,"MODERATE","MODERATE",True,True,True,False,[],"Common seating in Hebb.",address="2045 East Mall")
add("forestry-sciences-lounge","Forest Sciences Centre - Atrium","Forest Sciences Centre","FSC","ACADEMIC_LOUNGE","UBC_COMMUNITY",["FORESTRY"],None,ACAD,"QUIET","LOW",True,True,True,True,["NATURAL_LIGHT","WOOD_ATRIUM"],"Large atrium for the Faculty of Forestry.",address="2424 Main Mall")
add("chemistry-lounge","Chemistry Building - Study Area","Chemistry","CHEM","ACADEMIC_LOUNGE","UBC_COMMUNITY",["SCIENCE"],None,ACAD,"MODERATE","MODERATE",True,True,True,False,[],"Seating around the Chemistry lecture halls.",address="2036 Main Mall")
add("biological-sciences-lounge","Biological Sciences - Study Area","Biological Sciences","BIOL","ACADEMIC_LOUNGE","UBC_COMMUNITY",["SCIENCE"],None,ACAD,"MODERATE","MODERATE",True,True,True,False,[],"Common seating in Biological Sciences.",address="6270 University Boulevard")
add("esb-lounge","Earth Sciences Building - Study Area","Earth Sciences Building","ESB","ACADEMIC_LOUNGE","UBC_COMMUNITY",["SCIENCE"],None,ACAD,"MODERATE","LOW",True,True,True,False,[],"Hallway seating near the ESB lecture halls.",address="2207 Main Mall")
add("eos-lounge","Earth and Ocean Sciences - Study Area","Earth and Ocean Sciences","EOS","ACADEMIC_LOUNGE","UBC_COMMUNITY",["SCIENCE"],None,ACAD,"MODERATE","LOW",True,True,True,False,[],"Common seating in EOS.",address="6339 Stores Road")
add("lsc-atrium","Life Sciences Centre - Atrium","Life Sciences Centre","LSC","ACADEMIC_LOUNGE","UBC_COMMUNITY",["SCIENCE","MEDICINE"],None,ACAD,"MODERATE","MODERATE",True,True,True,True,["CAFE_ON_SITE","NATURAL_LIGHT"],"Large atrium with a cafe nearby.",address="2350 Health Sciences Mall")
add("macmillan-lounge","MacMillan Building - Study Area","MacMillan","MCML","ACADEMIC_LOUNGE","UBC_COMMUNITY",["LAND_FOOD"],None,ACAD,"MODERATE","LOW",True,True,True,False,["CAFE_ON_SITE"],"Land and Food Systems building with Agora Eats nearby.",address="2357 Main Mall")
add("fnh-lounge","Food, Nutrition and Health - Study Area","Food, Nutrition and Health","FNH","ACADEMIC_LOUNGE","UBC_COMMUNITY",["LAND_FOOD"],None,ACAD,"MODERATE","LOW",True,True,True,False,[],"Common seating in FNH.",address="2205 East Mall")
add("anso-lounge","Anthropology & Sociology - Study Area","Anthropology and Sociology","ANSO","ACADEMIC_LOUNGE","UBC_COMMUNITY",["ARTS"],None,ACAD,"MODERATE","LOW",True,True,True,False,[],"Common seating for Arts students.",address="6303 NW Marine Drive")
add("kenny-lounge","Douglas Kenny Building - Study Area","Douglas Kenny","KENN","ACADEMIC_LOUNGE","UBC_COMMUNITY",["ARTS"],None,ACAD,"MODERATE","LOW",True,True,True,False,[],"Psychology and Arts classroom building.",address="2136 West Mall")
add("mcdonald-lounge","J.B. MacDonald Building - Study Area","J.B. MacDonald","MCDN","ACADEMIC_LOUNGE","UBC_COMMUNITY",["MEDICINE"],None,ACAD,"QUIET","LOW",True,True,True,False,[],"Health-sciences building with a quiet feel.",address="2199 West Mall")
add("dempster-lounge","Hugh Dempster Pavilion - Study Area","Hugh Dempster Pavilion","DMP","ACADEMIC_LOUNGE","UBC_COMMUNITY",["SCIENCE","COMPUTER_SCIENCE"],None,ACAD,"MODERATE","MODERATE",True,True,True,False,["WHITEBOARDS_LIKELY"],"Teaching building with hallway seating.",address="6245 Agronomy Road")
add("klinck-lounge","Leonard S. Klinck (CSCI) - Study Area","Leonard S. Klinck","LSK","ACADEMIC_LOUNGE","UBC_COMMUNITY",[],None,ACAD,"MODERATE","LOW",True,True,True,False,[],"General classroom building.",address="6356 Agricultural Road")
add("orchard-commons-lounge","Orchard Commons - Study Lounges","Orchard Commons","ORCH","ACADEMIC_LOUNGE","UBC_COMMUNITY",["FIRST_YEAR"],None,ACAD,"MODERATE","MODERATE",True,True,True,True,["CAFE_ON_SITE"],"Home of Vantage College. Includes study space and a cafe.",address="6363 Agronomy Road")
add("ponderosa-commons-lounge","Ponderosa Commons - Study Lounges","Ponderosa Commons North","PCN","ACADEMIC_LOUNGE","UBC_COMMUNITY",[],None,ACAD,"MODERATE","MODERATE",True,True,True,True,[],"Central-campus building with study and dining space.",address="6445 University Boulevard")
add("cirs-atrium","CIRS - Atrium","Centre for Interactive Research on Sustainability","CIRS","ACADEMIC_LOUNGE","OPEN",[],None,ACAD,"QUIET","LOW",True,True,True,True,["NATURAL_LIGHT","ATRIUM"],"Bright public atrium in a sustainability building.",address="2260 West Mall")
add("music-building-lounge","Music Building - Study Area","Music","MUSC","ACADEMIC_LOUNGE","UBC_COMMUNITY",["ARTS"],None,ACAD,"LIVELY","LOW",True,True,True,False,["PRACTICE_NOISE"],"Expect music practice noise nearby.",address="6361 Memorial Road")

# --- engineering precinct
add("edc-informal","EDC - Informal Learning Spaces","Wayne and William White Engineering Design Centre","EDC","ENGINEERING_SPACE","UBC_COMMUNITY",["ENGINEERING"],near(ENG,-0.0004,0.0002),ENGH,"MODERATE","HIGH",True,True,True,True,["GROUP_STUDY_TABLES","ENGINEERING_STUDENTS_SPACE"],"Three-storey engineering student centre with over 140 seats. Published hours are not 24/7.","SOURCED",address="2345 East Mall")
add("ceme-atrium","CEME - Atrium & Study Areas","Civil and Mechanical Engineering","CEME","ENGINEERING_SPACE","UBC_COMMUNITY",["ENGINEERING"],near(ENG,0.0006,0.0010),ACAD,"MODERATE","MODERATE",True,True,True,True,["NATURAL_LIGHT"],"Civil and Mechanical Engineering building.",address="6250 Applied Science Lane")
add("esc-student-centre","Engineering Student Centre (ESC)","Engineering Student Centre","ESC","ENGINEERING_SPACE","UBC_COMMUNITY",["ENGINEERING"],near(ENG,0.0000,0.0008),ENGH,"LIVELY","HIGH",True,True,True,True,["ENGINEERING_STUDENTS_SPACE","SOCIAL_HUB"],"Engineering Undergraduate Society hub. Social and often busy.",address="2335 Engineering Road")
add("chbe-lounge","CHBE Building - Study Areas","Chemical and Biological Engineering Building","CHBE","ENGINEERING_SPACE","UBC_COMMUNITY",["ENGINEERING"],None,ACAD,"MODERATE","LOW",True,True,True,True,["NATURAL_LIGHT"],"Chemical and Biological Engineering building.",address="2360 East Mall")
add("frank-forward-lounge","Frank Forward Building - Study Area","Frank Forward","FORW","ENGINEERING_SPACE","UBC_COMMUNITY",["ENGINEERING"],None,ACAD,"QUIET","LOW",True,True,True,False,[],"Smaller engineering building. Usually calm.",address="6350 Stores Road")
add("brimacombe-lounge","Brimacombe Building - Study Area","The Brimacombe Building","BRIM","ENGINEERING_SPACE","UBC_COMMUNITY",["ENGINEERING"],near(ENG,-0.0008,0.0004),ACAD,"MODERATE","LOW",True,True,True,False,[],"Engineering research and teaching building.",address="2355 East Mall")

# --- residence study spaces (resident-only: room card)
RES_NOTE = "Residents only (room card). Open to UBC-wide students only if you are signed in by a resident."
for rid, rname, rcode, raddr, rfeat, rdesc in [
    ("vanier-commonsblock","Place Vanier - Commonsblock Study Spaces","VANIER","Place Vanier",["MEAL_PLAN_NEARBY"],"First-year residence. UBC describes lots of study spaces here."),
    ("totem-commonsblock","Totem Park - Commonsblock Study Spaces","TOTEM","Totem Park",["MEAL_PLAN_NEARBY"],"First-year residence commonsblock."),
    ("gage-commonsblock","Walter Gage - Commonsblock Study Spaces","GAGE","Walter Gage",["NEAR_BUS_EXCHANGE"],"Residence near the bus exchange and recreation facilities."),
    ("marine-drive-commonsblock","Marine Drive - Commonsblock Study Spaces","MARD","Marine Drive",["QUIET_WEST_CAMPUS"],"Quiet west-campus residence. Reported 24/7 room-card access to commonsblock study spaces."),
    ("orchard-residence-lounge","Orchard Commons Residence - Study Lounges","ORCH-RES","Orchard Commons",["MEAL_PLAN_NEARBY"],"First-year residence tower with study lounges."),
    ("ponderosa-residence-lounge","Ponderosa Commons Residence - Study Lounges","PCN-RES","Ponderosa Commons",["CENTRAL_CAMPUS"],"Upper-year residence in the heart of campus."),
    ("exchange-residence-lounge","Exchange Residence - Study Lounges","EXCH","Exchange",["NEAR_BUS_EXCHANGE"],"Upper-year residence beside the bus exchange."),
    ("brock-commons-lounge","Brock Commons - Study Lounges","BRCS","Brock Commons",["CENTRAL_CAMPUS"],"Upper-year tall-wood residence near the Nest."),
]:
    add(rid,rname,rname.split(" - ")[0],rcode,"RESIDENCE","RESIDENTS_ONLY",["RESIDENCE:"+raddr],None,ALWAYS,"QUIET","LOW",True,True,True,True,rfeat,rdesc,residence=raddr,accessNote=RES_NOTE)

# --- cafes (from the team's PDF: ratings are a Google snapshot, hours are as listed there)
def cafe(id,name,code,addr,coords,hours,rating,count,noise,outlets,group,feat,desc,conf="SOURCED"):
    add(id,name,name,code,"CAFE","OPEN",[],coords,hours,noise,"MODERATE",outlets,group,True,True,feat,desc,conf,address=addr,googleRating=rating,googleRatingCount=count,ratingSource="team PDF (Google snapshot)")
M=lambda o,c:H(o,c)
cafe("bean-around-the-world","Bean Around The World Coffee House & Bistro","BEAN","6308 Thunderbird Blvd",None,week(M("08:00","18:00"),M("08:00","17:00"),M("08:00","17:00")),4.0,514,"QUIET",False,True,["NATURAL_LIGHT","LAPTOP_FRIENDLY"],"Rustic, peaceful and bright. Seating can fill up when people spread out.")
cafe("loafe-sauder","Loafe Cafe - Sauder","ANGU","2053 Main Mall (Henry Angus)",near(ANGUS,0.0001,0.0001),week(M("07:30","18:00"),M("09:00","15:00"),M("09:00","15:00")),3.8,65,"MODERATE",True,True,["LAPTOP_FRIENDLY","PATIO","SEATS_106"],"Study tables, Wi-Fi and a calmer vibe than the big campus hubs.")
cafe("loafe-alumni","Loafe Cafe - Alumni Centre","ALUM","6163 University Blvd",None,week7(*[M("07:30","18:00")]*4,M("07:30","19:00"),M("09:00","17:00"),M("09:00","17:00")),4.1,460,"MODERATE",True,True,["OUTLETS","PATIO","LAPTOP_FRIENDLY"],"Bright and airy with outlets and Wi-Fi. Gets packed at peak study hours.")
cafe("stir-it-up","Stir It Up Cafe","BUCH","1866 Main Mall (Buchanan)",near(BUCH,0.0001,0.0000),week7(*[M("07:30","18:00")]*3,M("07:30","16:00"),M("07:30","16:00"),CL,CL),3.0,42,"MODERATE",False,True,["LAPTOP_FRIENDLY"],"Cafe-style seating for solo or group work. Weekend hours not listed (assumed closed).")
cafe("hero-coffee","Hero Coffee + Market","ORCH","6363 Agronomy Rd",None,week(M("08:00","17:00"),CL,CL),4.1,55,"MODERATE",False,True,[],"In Orchard Commons. Hours were not in the notes: verify.","ESTIMATED")
cafe("blue-chip-nest","Blue Chip Cafe (AMS Nest)","NEST","6133 University Blvd #1302",near(NEST,0.0000,0.0001),week(M("07:00","19:00"),M("09:00","17:00"),M("09:00","17:00")),4.1,400,"LIVELY",True,True,["COOKIES","BUSY_SOCIAL_HUB"],"Student staple. Lines and Nest seating get busy.")
cafe("jj-bean-univ-blvd","JJ Bean Coffee Roasters","JJB","6005 University Blvd",None,week(M("07:00","19:00"),M("08:00","17:00"),M("08:00","17:00")),4.3,411,"MODERATE",False,True,["PATIO","TWO_STOREY","NEAR_TRANSIT"],"Near transit with two floors and a patio. Good for a short session.")
cafe("great-dane-coffee","Great Dane Coffee","GDC","6011 Walter Gage Rd",None,week(M("07:30","18:00"),M("09:00","17:00"),M("09:00","17:00")),4.3,625,"LIVELY",False,False,["PATIO"],"Specialty coffee. Compact indoors, better for quick stops and patio hangs.")
cafe("mighty-oak-well","The Mighty Oak @ the Well Cafe","OAK","5800 University Blvd (Regent College)",None,week(M("08:00","15:00"),CL,CL),4.7,33,"QUIET",False,False,[],"Highly rated daytime spot.")
cafe("cafe-ami","Cafe Ami (Brain Health)","DMCBH","2215 Wesbrook Mall",near(WOOD,0.0004,-0.0007),week(M("07:30","16:30"),M("07:30","16:30"),M("07:30","16:30")),3.8,62,"MODERATE",False,False,[],"Good for a daytime break. In the Djavad Mowafaghian Centre for Brain Health.")
cafe("agora-eats","Agora Eats Cafe","MCML","2357 Main Mall",None,week(M("10:00","14:00"),CL,CL),4.7,73,"MODERATE",False,True,["STUDENT_RUN","NON_PROFIT"],"Student- and volunteer-run cafe with short weekday lunch hours.")
cafe("perugia-caffe","Perugia Italian Caffe","LSC","2350 Health Sciences Mall",None,week7(*[M("07:30","15:00")]*4,M("07:30","12:00"),CL,CL),3.2,167,"MODERATE",False,False,[],"Morning to early-afternoon spot by the LSC atrium.")
cafe("cedar-cafe-moa","Cedar Cafe at MOA","MOA","6393 NW Marine Dr",(49.2695,-123.2599),week(*[M("10:00","17:00")]*3),4.4,18,"QUIET",False,False,[],"Museum cafe, best for a relaxed break.")
cafe("starbucks-univ-blvd","Starbucks Coffee Company","SBX","6200 University Blvd",None,week(M("07:00","18:00"),M("10:00","17:00"),CL),2.6,166,"LIVELY",False,False,["LIMITED_SEATING"],"Little or no indoor seating reported. Better for takeaway than studying.")

# ---------------------------------------------------------------- build
def haversine_m(a, b):
    R=6371000.0; p1,p2=math.radians(a[0]),math.radians(b[0]); dp=p2-p1; dl=math.radians(b[1]-a[1])
    x=math.sin(dp/2)**2+math.cos(p1)*math.cos(p2)*math.sin(dl/2)**2
    return 2*R*math.asin(math.sqrt(x))

def validate(r, idx):
    """Mirror of StudySpot / DailyHours rules in the Java loader."""
    errs=[]
    if not re.fullmatch(r"[A-Za-z0-9_-]+", r["id"]): errs.append("id has characters photo lookup rejects")
    for k in ("id","name","building"):
        if not str(r.get(k,"")).strip(): errs.append(k+" blank")
    if r["crowding"] not in ("LOW","MODERATE","HIGH","UNKNOWN"): errs.append("bad crowding")
    if r.get("noiseLevel") not in (None,"QUIET","MODERATE","LIVELY"): errs.append("bad noise")
    wh=r["weeklyHours"]
    for d in DAYS:
        h=wh.get(d)
        if h is None: errs.append("missing "+d); continue
        if not h["closed"]:
            try: o=time.fromisoformat(h["opens"]); c=time.fromisoformat(h["closes"])
            except Exception: errs.append(d+" bad time"); continue
            if not o<c: errs.append(d+" opens>=closes")
    if (r.get("latitude") is None)!=(r.get("longitude") is None): errs.append("lat/lng must be paired")
    if r.get("latitude") is not None and not (-90<=r["latitude"]<=90 and -180<=r["longitude"]<=180): errs.append("coords range")
    return [f"record {idx} ({r['id']}): {e}" for e in errs]

def main():
    base=json.load(open(ROOT/"data"/"study_spaces.base.json",encoding="utf-8"))
    g_path=ROOT/"data"/"google_enrichment.json"
    google=json.load(open(g_path,encoding="utf-8")) if g_path.exists() else {}
    out=[]
    for b in base:
        code,cat,access,aud,feat,food=OVERLAY[b["id"]]
        r=dict(b); r.update(buildingCode=code,category=cat,accessPolicy=access,audience=aud,features=feat,
                            onSiteFood=food,confidence="SOURCED_BASE",coordsStatus="APPROX")
        out.append(r)
    for n in NEW:
        lat,lng=(n["coords"] if n["coords"] else (None,None))
        r={"id":n["id"],"name":n["name"],"building":n["building"],"individualStudy":n["indiv"],"groupStudy":n["group"],
           "chargingOutlets":n["outlets"],"crowding":n["crowd"],"weeklyHours":n["hours"],"accessibleEntry":n["acc"],
           "crowdingTimestamp":None,"latitude":lat,"longitude":lng,"noiseLevel":n["noise"],
           "buildingCode":n["code"],"category":n["cat"],"accessPolicy":n["access"],"audience":n["aud"],
           "features":n["feat"],"description":n["desc"],"confidence":n["conf"],
           "coordsStatus":"APPROX" if n["coords"] else "NEEDS_LOOKUP","personalRating":None,"vending":None}
        r.update(n["extra"]); out.append(r)
    # merge Google enrichment (exact coords, rating, place id), if the cache exists
    for r in out:
        e=google.get(r["id"])
        if e:
            if e.get("lat") is not None: r["latitude"],r["longitude"],r["coordsStatus"]=e["lat"],e["lng"],"GOOGLE"
            for k_src,k_dst in (("rating","googleRating"),("ratingCount","googleRatingCount"),("placeId","googlePlaceId")):
                if e.get(k_src) is not None: r[k_dst]=e[k_src]
    # nearby food: cafes within 350 m (needs coords) + same-building cafes
    cafes=[r for r in out if r.get("category")=="CAFE"]
    for r in out:
        if r.get("category") in ("CAFE","RESIDENCE"): r.setdefault("nearbyFood",[]); continue
        nf=[]
        for c in cafes:
            same=r.get("buildingCode") and r.get("buildingCode")==c.get("buildingCode")
            d=None
            if r.get("latitude") is not None and c.get("latitude") is not None:
                d=haversine_m((r["latitude"],r["longitude"]),(c["latitude"],c["longitude"]))
            if same or (d is not None and d<=350):
                nf.append({"id":c["id"],"name":c["name"],"walkMinutes":max(1,round((d if d is not None else 60)/80.0))})
        nf.sort(key=lambda x:x["walkMinutes"]); r["nearbyFood"]=nf[:4]
    problems=[]; ids=set()
    for i,r in enumerate(out):
        problems+=validate(r,i)
        if r["id"] in ids: problems.append(f"duplicate id {r['id']}")
        ids.add(r["id"])
    if problems:
        print("VALIDATION FAILED:"); [print(" ",p) for p in problems]; sys.exit(1)
    json.dump(out,open(ROOT/"data"/"study_spaces.json","w",encoding="utf-8"),indent=2,ensure_ascii=False)
    with open(ROOT/"data"/"verification_checklist.csv","w",newline="",encoding="utf-8-sig") as f:
        w=csv.writer(f); w.writerow(["id","name","category","confidence","coordsStatus","hasLat","noise(check)","outlets(check)","vending machine? (fill in)","personal rating 1-5 (fill in)","verified by"])
        for r in out:
            if r["confidence"]!="SOURCED" or r["coordsStatus"]!="GOOGLE":
                w.writerow([r["id"],r["name"],r["category"],r["confidence"],r["coordsStatus"],r["latitude"] is not None,r["noiseLevel"],r["chargingOutlets"],"","",""])
    by={}
    for r in out: by[r["category"]]=by.get(r["category"],0)+1
    print(f"OK: {len(out)} spots written, 0 validation problems")
    print("by category:",dict(sorted(by.items())))
    print("with coordinates:",sum(r["latitude"] is not None for r in out),"| need lookup:",sum(r["latitude"] is None for r in out))
if __name__=="__main__": main()
