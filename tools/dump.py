from pathlib import Path
import subprocess,re,zipfile
here=Path(__file__).resolve().parent
jar=next(here.parents[3].glob('1.21.11*/粘液*/server/plugins/*FinalTECH*.jar'))
with zipfile.ZipFile(jar) as z:
    names=[n[:-6].replace('/','.') for n in z.namelist() if n.endswith('.class') and n.rsplit('/',1)[-1].split('.')[0] in ('SetupUtil','FinalTechRecipes','FinalTechItems','FinalTechItemStacks','DustFactoryStone','DustFactoryDirt','UnorderedDust','OrderedDust','DustFactoryOperation','Gearwheel','BasicLogicFactory','DustGenerator')]
    names += [n[:-6].replace('/','.') for n in z.namelist() if n.endswith('.class') and n.rsplit('/',1)[-1].split('.')[0] in ('BedrockCraftTable', 'OrderedDustFactoryStoneMenu', 'DustFactoryDirtMenu', 'ManualGoldPan','ManualOreWasher','ManualCraftingTable','BasicCobbleFactory','BasicStoneFactory','BasicDustFactory','ManualComposter','ManualHeatedPressureChamber','ManualAncientAltar','BasicGenerator','AbstractManualMachine','ManualGrindStone','ManualOreCrusher','Crucible','ManualCompressor','MatrixCraftingTable','RecipeUtil','AdvancedGenerator','CarbonadoGenerator','AbstractCubeElectricGenerator','ManualCrucible','NormalStorageUnit','DividedStorageUnit','LimitedStorageUnit','RandomAccessStorageUnit','RandomOutputStorageUnit','SuperPickaxe','SuperHoe','SuperAxe','SuperShovel','ResearchUnlockTicket','MagicHypnotic')]
for name in names:
    if (here/(name.split('.')[-1]+'.txt')).exists(): continue
    t=subprocess.check_output(['javap','-J-Dfile.encoding=UTF-8','-c','-p','-classpath',str(jar),name]).decode('utf8',errors='replace')
    t=re.sub(r'(?:[a-zA-Z_0-9]+/)+([A-Za-z_$0-9]+)',r'\1',t)
    t=re.sub(r' *#\d+ +// (?:Field |Method |class )?', ' ',t)
    t=re.sub(r'^ +\d+: +','',t,flags=re.M)
    t=re.sub(r'(?<=\w):L[^;]*;', '',t)
    cls=name.split('.')[-1]
    (here/(cls+'.txt')).write_text(t,encoding='utf8')
    print(cls,len(t),flush=True)
