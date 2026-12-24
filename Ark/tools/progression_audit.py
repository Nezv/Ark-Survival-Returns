"""Deterministic early-game route and structural reachability audit. No game required."""
import argparse
import io
import json
import math
import re
import subprocess

import zipfile
from collections import Counter, defaultdict
from copy import copy, deepcopy
from pathlib import Path, PurePosixPath

import workstation_plan as w

A = w.NS + ':'
M = 'minecraft:'
KNIFE = A+'flint_knife'
FIBER = A+'plant_fiber'
AXE, PICK = A+'stone_hatchet', A+'rock_pickaxe'
FIRE, FORGE = A+'stone_fire', A+'primitive_forge'
JAVA = Path('src/main/java/dev/nez/arksurvivalreturns')
BUDGET = w.ARK/'design/progression/budgets.json'


def read(p):
    return p.read_text(encoding='utf-8')


def load(p):
    return json.loads(read(p))


class Archived(PurePosixPath):
    """Read the selected Git tree without extracting thousands of tiny files."""
    def read_text(self, encoding='utf-8'):
        return self.files[self.as_posix()].decode(encoding)

    def is_file(self):
        return self.as_posix() in self.files

    exists = is_file

    def rglob(self, pattern):
        return (p for p in self.paths if p.is_relative_to(self) and p.match(pattern))

    def glob(self, pattern):
        return (p for p in self.rglob(pattern) if p.parent == self)


def snapshot(ref):
    if not ref:
        return w.ARK
    commit = subprocess.check_output(['git', 'rev-parse', '--verify', '--end-of-options',
                                      ref+'^{commit}'], cwd=w.ARK, text=True).strip()
    paths = ['design/workstations', 'src/main/resources/data/'+w.NS+'/tech_tree',
             *[str(JAVA.as_posix())+'/'+p for p in ('Config.java', 'feature/primitive',
               'feature/theme', 'feature/taming', 'feature/camp/CampMaterials.java', 'feature/creature/Species.java',
               'feature/kitchen', 'feature/station/CrusherRecipes.java')],
             *['src/generated/resources/data/'+w.NS+'/'+p for p in
               ('recipe', 'tags/item', 'loot_table', 'loot_modifiers', 'worldgen/placed_feature')]]
    archive = subprocess.check_output(['git', 'archive', '--format=zip', commit+':Ark', *paths], cwd=w.ARK.parent)
    with zipfile.ZipFile(io.BytesIO(archive)) as z:
        Archived.files = {p:z.read(p) for p in z.namelist() if not p.endswith('/')}
    Archived.paths = list(map(Archived, Archived.files))
    root = Archived('.')
    w.load = load  # plan's default loader casts back to a filesystem Path
    for key in ('DESIGN', 'ARK_DATA', 'POLICY', 'PRIMITIVE'):
        setattr(w, key, root/getattr(w, key).relative_to(w.ARK).as_posix())
    return root


def mean(x):
    if isinstance(x, dict):
        return (x.get('min', x.get('min_inclusive')) + x.get('max', x.get('max_inclusive'))) / 2
    return x


def drops(table, knife=False):
    """Expected stacks for ordinary unenchanted breaks and unfired kills."""
    def factor(node):
        n = mean(node.get('rolls', 1))
        for c in node.get('conditions', []):
            if c['condition'].endswith('random_chance'):
                n *= c['chance']
            if c['condition'].endswith('table_bonus'):
                n *= c['chances'][0]
            if c['condition'].endswith('match_tool'):
                return 0
        stack = 1
        for f in node.get('functions', []):
            if f['function'].endswith('set_count'):
                if 'flint_knife' in str(f.get('conditions')) and not knife:
                    continue
                stack = mean(f['count']) if not f.get('add') else stack+mean(f['count'])
        return n*stack

    result = Counter()
    for pool in table['pools']:
        total = sum(e.get('weight', 1) for e in pool['entries'])
        for e in pool['entries']:
            weight = e.get('weight', 1)/total
            while 'children' in e:
                e = e['children'][0 if knife and 'flint_knife' in str(e) else -1]
            if 'name' in e:
                result[e['name']] += weight*factor(e)*factor(pool)
    return +result


# Observations are pooled by exposure, not by averaging two rates. Allocate the
# measured walking distance to searches, then fit remaining seconds to actions.
sessions = [(42.5, 167, 94, 26, 8, 24, 1700), (31.5, 234, 135, 23, 40, 21, 1300)]
minutes, *counts, metres = map(sum, zip(*sessions))
effort = [1, 1, 2, 1, 3]
search = [1, 16/22, 9, 16/2.2, 2]
action = (minutes*60-metres/4.3)/sum(n*k for n,k in zip(counts, effort))
walk = metres/4.3/sum(n*k for n,k in zip(counts, search))
LEAF, GRASS, BUSH, ROCK, LOG = [action*k+walk*d for k,d in zip(effort, search)]


class World:
    def __init__(self, root):
        java = root/JAVA.as_posix()
        config = read(java/'Config.java')
        self.c = c = {k:float(v) for k,v in re.findall(r'defineInRange\("(\w+)", ([\d.]+)', config)}
        self.torpor = int(re.search(r'case MEDIUM -> (\d+)', config)[1])
        profile = read(java/'feature/taming/CreatureProfileRegistry.java')
        target = re.search(r'TRICERATOPS, TamingMethod.KNOCKOUT, (\d+), .*?, ([\d.]+)\);', profile)
        self.target = int(target[1])
        self.resistance = float(target[2])
        camp = read(java/'feature/camp/CampMaterials.java')
        self.knife_life = int(re.search(r'FLINT = new ToolMaterial\([^,]+, (\d+)', camp)[1])
        species = read(java/'feature/creature/Species.java')
        self.hp = {k:float(v) for k,v in re.findall(r'\("(\w+)", "[^"]+", ([\d.]+),', species)}
        primitive = read(java/'feature/primitive/PrimitiveContent.java')
        self.life = int(re.search(r'ROCK_TOOL = new ToolMaterial\([^,]+, (\d+)', primitive)[1])
        self.damage = 1+float(re.search(r'AxeItem\(ROCK_TOOL, ([\d.]+)', primitive)[1])
        tree = load(root/'src/main/resources/data'/w.NS/'tech_tree/tree.json')
        self.nodes = tree['nodes']
        self.steps = {a['id']:a['order']+1 for a in tree['ages']}
        # Unassigned third-party grid recipes do not run on Ark benches.
        self.source = s = w.Source()
        if not s.jar:
            raise SystemExit(f'Missing vanilla data: {w.JAR}')
        records, designs, _ = w.plan(s)
        self.recipes = defaultdict(list)
        self.absent = defaultdict(set)
        for bench, data in w.compile_benches(records, designs).items():
            for _, entry in w.design_entries(data):
                for v in entry.get('variants', []):
                    if v.get('apply'):
                        continue
                    if bench not in w.SHIPPED and not (v.get('time') and bench in ('campfire','primitive_forge')):
                        self.absent[bench].add(v['item'])
                        continue
                    station = '' if bench == 'inventory' else data['station']
                    self.recipes[v['item']].append([station, entry['level'], v['cost'], v['count'], v.get('time',0)])
        batch = c['batchTicks']/20
        for item in s.members('#'+A+'farm/drying_inputs'):
            meat = item in s.members('#minecraft:meat')+s.members('#minecraft:fishes')
            out = A+('dried_meat' if meat else 'dried_ration')
            self.recipes[out].append([A+'drying_rack',0,{item:1},1,batch*c['dryingBatches']])
        crusher = read(java/'feature/station/CrusherRecipes.java')
        for item,out,n,t in re.findall(r'of\(Items\.(\w+), Items\.(\w+), (\d+), (\d+)\)',crusher):
            self.recipes[M+out.lower()].append([A+'crusher',0,{M+item.lower():1},int(n),int(t)/20])
        pot = read(java/'feature/kitchen/CookingRecipes.java')
        for match,out in re.findall(r'if \(count\(slots, (.*?)return new ItemStack\(ModContent\.(\w+)',pot,re.S):
            cost = {}
            for kind,n in re.findall(r'(?:CookingRecipes::is|ItemTags\.|Items\.)(\w+)\)* == (\d+)',match):
                key = {'DriedFood':A+'dried_ration','ArkBerry':A+'amarberry','MEAT':A+'raw_herbivore_meat'}.get(kind,M+kind.lower())
                cost[key] = int(n)
            if sum(cost.values()) == 4:
                self.recipes[A+out.lower()].append([A+'cooking_pot',0,cost,1,batch*c['cookBatches']])

        def vanilla(block):
            return drops(json.loads(s.jar.read('data/minecraft/loot_table/blocks/'+block+'.json')))

        def ark(name):
            return load(w.ARK_DATA/'loot_table'/(name+'.json'))

        self.sources = {}
        def add(name, loot, time, tool=''):
            for item in loot:
                self.sources[item] = (name,loot,time,tool)

        for block,seconds,tool in [('oak_log',LOG,AXE),('stone',3,PICK),('clay',6,''),
                                   ('copper_ore',35,PICK),('coal_ore',18,PICK),('gravel',4,''),
                                   ('sand',4,''),('dirt',3,''),('iron_ore',45,PICK),
                                   ('gold_ore',75,A+'bronze_pickaxe'),('diamond_ore',180,A+'bronze_pickaxe'),
                                   ('redstone_ore',65,A+'bronze_pickaxe'),('lapis_ore',60,PICK)]:
            add(block,vanilla(block),seconds,tool)
        add('tin_ore',drops(ark('blocks/tin_ore')),75,PICK)
        self.leaves = vanilla('oak_leaves')[M+'stick']
        add('leaves',{M+'stick':self.leaves+c['leafStickChance']},LEAF)
        placed = w.ARK_DATA/'worldgen/placed_feature/loose_rock.json'
        self.density = 0
        if placed.exists():
            self.density = 2.2*mean(load(placed)['placement'][0]['count'])/3.5
            if self.density:
                add('loose_rock',drops(ark('blocks/loose_rock')),action+walk*16/self.density)
        grass = Counter()
        self.cut = Counter()
        for path in (w.ARK_DATA/'loot_modifiers').glob('grass*.json'):
            mod = load(path)
            if 'minecraft:blocks/short_grass' in str(mod['conditions']):
                table = ark(mod['table'].split(':')[1])
                grass.update(drops(table))
                self.cut.update(drops(table, knife=True))
        add('grass',grass,GRASS)
        for path in (w.ARK_DATA/'loot_table/blocks').glob('*berry_bush.json'):
            add(path.stem,drops(load(path)),BUSH*4)
        self.animal = drops(ark('entities/lystrosaurus'))
        add('hunt',self.animal,0)
        self.resolve()

    def resolve(self):
        """Least fixed point. Cyclic conversions cannot supply their own seed."""
        tags = {i for rs in self.recipes.values() for _,_,cost,_,_ in rs for i in cost if i.startswith('#')}
        self.tags = {i:self.source.members(i,common=True) for i in tags}
        rank = self.rank = {'':0}
        self.best = {}
        changed = True
        while changed:
            changed = False
            for item,(_,_,_,tool) in self.sources.items():
                if tool in rank and item not in rank:
                    rank[item] = 1+rank[tool]
                    changed = True
            for tag,items in self.tags.items():
                for i in items:
                    if rank.get(i,1e9)<rank.get(tag,1e9):
                        rank[tag] = rank[i]
                        self.best[tag] = i
                        changed = True
            for item,rs in self.recipes.items():
                if item in self.sources:
                    continue
                for r in rs:
                    bench,level,cost,_,_ = r
                    deps = [bench,*cost]
                    if all(i in rank for i in deps):
                        value = 1+max(rank[i] for i in deps)+level+(5 if bench else 0)
                        if value < rank.get(item,1e9):
                            rank[item] = value
                            self.best[item] = r
                            changed = True

    def reason(self,item,path=()):
        if item in path:
            return 'cycle '+' -> '.join(map(short,path+(item,)))
        if item in self.sources:
            return self.reason(self.sources[item][3],path+(item,))
        if item in self.tags:
            return 'no reachable '+item
        if item not in self.recipes:
            return 'missing source or recipe '+short(item)
        for dep in [self.recipes[item][0][0],*self.recipes[item][0][2]]:
            if dep not in self.rank:
                return self.reason(dep,path+(item,))
        return 'no route'


def short(item):
    return item.split(':')[-1]


class Stuck(Exception):
    pass


class Player:
    def __init__(self,world,players):
        self.world = world
        self.c = world.c
        self.players = players
        self.deadline = math.inf
        self.bag = Counter()
        self.life = Counter()
        self.placed = set()
        self.xp = self.level = self.kills = 0
        self.earned = set()
        self.first = set()
        self.gates = set()
        self.time = Counter()
        self.placed_at = {}
        self.raw = Counter()
        self.fuel = Counter()
        self.seen = defaultdict(set)

    def award(self,n):
        self.xp += n
        while self.level < self.c['cap']:
            cost = math.ceil(self.c['baseXp']*(self.level+1)**self.c['exponent'])
            if self.xp < cost:
                break
            self.xp -= cost
            self.level += 1

    def event(self,kind,item):
        for node in self.world.nodes:
            if node['id'] in self.earned or not self.earned.issuperset(node['requires']):
                continue
            t = node['trigger']
            if kind != t['type']:
                continue
            items = t.get('items',t.get('blocks',[t.get('kind','')]))
            if item not in items:
                continue
            seen = self.seen[node['id']]
            seen.add(item)
            if t.get('distinct') and not seen.issuperset(items):
                continue
            self.earned.add(node['id'])
            self.award(self.c['techNode']*self.world.steps[node['age']])

    def tool(self,item,wear):
        if not self.life[item]:
            self.take(item)
            self.life[item] = self.world.knife_life if item == KNIFE else self.world.life
        self.life[item] = max(0,self.life[item]-wear)

    def hunt(self):
        # Stratified samples across the first zone. The lead player lands the kill.
        level = (50,30,70,40,60)[self.kills%5]
        base = self.world.hp['lystrosaurus']
        hp = min(1024,base*(1+self.c['healthGrowth']*(level-1)**.85))
        axe = self.life[AXE] or self.bag[AXE]
        hits = math.ceil(hp/(self.world.damage if axe else 1))
        if axe:
            for _ in range(hits):
                self.tool(AXE,2)
        self.time['hunt'] += 60/self.players + hits*(1.5 if axe else .65)
        self.kills += 1
        self.event('event','damage_creature')
        self.award(round(self.c['killPerLevel']*level*max(.25,min(4,base/50))))
        self.receive(self.world.animal,1)

    def receive(self,loot,n):
        for item,y in loot.items():
            before = int(self.bag[item])
            self.bag[item] += y*n
            if int(self.bag[item]) > before:
                self.event('collect',item)

    def gather(self,item,need):
        name,loot,time,tool = self.world.sources[item]
        if name == 'hunt':
            self.hunt()
            return
        if name == 'grass' and self.life[KNIFE]:
            loot = self.world.cut
            need = min(need, self.life[KNIFE]*loot[item])
            tool = KNIFE
        if name == 'leaves' and 'axeStickChance' in self.c and (self.life[AXE] or self.bag[AXE]):
            loot = {item:self.world.leaves+self.c['axeStickChance']}
            tool = AXE
        count = math.ceil(need/loot[item])
        if tool:
            for _ in range(count):
                self.tool(tool,1)
        self.time[name] += math.ceil(count/(1 if tool else self.players))*time
        self.receive(loot,count)

    def place(self,bench):
        if bench and bench not in self.placed:
            self.take(bench)
            self.placed.add(bench)
            self.time['placement'] += 4
            self.placed_at[bench] = (sum(self.time.values())/60,len(self.placed-{FIRE,bench}),self.level)

    def heat(self,bench,seconds):
        if bench == A+'cooking_pot':
            bench = FIRE
            self.place(FIRE)
        if bench not in (FIRE,FORGE):
            return
        burn = 15*(self.c['stoneFireFuelFactor'] if bench == FIRE else 1)
        if self.fuel[bench] < seconds:
            logs = math.ceil((seconds-self.fuel[bench])/burn)
            self.take(M+'oak_log',logs)
            if bench == FIRE and not self.fuel[bench]:
                if not self.life['starter']:
                    self.take(A+'fire_starter')
                    self.life['starter'] = 16
                attempts = math.ceil(1/self.c['fireStarterChance'])
                self.life['starter'] -= attempts
                self.time['lighting'] += attempts
                self.event('place_block',FIRE)
            self.fuel[bench] += logs*burn
        self.fuel[bench] -= seconds

    def take(self,item,n=1):
        if item.startswith('#'):
            item = self.world.best.get(item,item)
        if item not in self.world.rank:
            raise Stuck(self.world.reason(item))
        if item in self.world.sources:
            self.raw[short(item)] += n
        while self.bag[item]+1e-8 < n:
            if item in self.world.sources:
                self.gather(item,n-self.bag[item])
            else:
                bench,level,cost,count,seconds = self.world.best[item]
                self.place(bench)
                runs = math.ceil((n-self.bag[item])/count)
                for key,num in cost.items():
                    self.take(key,num*runs)
                self.required = max(self.required,level)
                if self.level < level:
                    self.gates.add(f'{short(item)} needs {level}, held {self.level}')
                while self.level < level:
                    if sum(self.time.values()) >= self.deadline or self.level >= self.c['cap'] or not self.c['killPerLevel']:
                        raise Stuck(f'{short(item)} level {level}, held {self.level} after {self.kills} hunts')
                    self.hunt()
                if seconds:
                    seconds *= runs*({FIRE:self.c['stoneFireCookFactor'],FORGE:self.c['forgeTimeFactor']}.get(bench,1))
                    self.heat(bench,seconds)
                    self.time[short(bench)] += seconds
                else:
                    self.time['craft'] += 3*runs
                    if item not in self.first:
                        self.first.add(item)
                        self.award(self.c['firstCraft']+level*self.c['firstCraftPerLevel'])
                    self.event('craft',item)
                self.receive({item:count},runs)
        self.bag[item] -= n

    def tame(self):
        c = self.c
        self.take(M+'bow')
        shots = math.ceil(self.world.torpor/(c['tranquilizerArrowPotency']*self.world.resistance))
        self.take(A+'tranquilizer_arrow',shots)
        interval = max(c['minimumFeedIntervalTicks']/20,c['hungerReductionPerMeal']/c['hungerIncreasePerSecond'])
        meals = math.ceil(math.ceil(self.world.target*20/c['minimumFeedIntervalTicks'])/c['handMealMultiplier'])
        self.take(A+'amarberry',int(meals*c['foodUnitsPerMeal']))
        duration = (meals-1)*interval
        loss = max(0,duration-c['torporRecoveryDelayTicks']/20)*c['torporRecoveryPerSecond']
        if loss >= 1-c['wakeThresholdRatio']:
            self.take(A+'narcotics',math.ceil(loss*self.world.torpor/c['narcoticsPotency']))
        self.life['bow'] = 384-shots
        self.time['taming'] += 60/self.players+shots*2+duration
        self.award(round(c['tamePerLevel']*50*self.world.hp['triceratops']/50))
        self.event('tame','')
        self.bag[M+'bow'] += 1

    def run(self,budgets):
        failed = False
        self.deadline = 60*max(b["minutes"] for b in budgets.values())
        print(f'\n{self.players} player(s) | minutes | prior benches | need/held | raw spent this step | longest step or blocker')
        for title,limit in budgets.items():
            self.required = 0
            before = self.time.copy()
            raw = self.raw.copy()
            reason = ''
            try:
                # Invest in a field knife once the opening tools are safe.
                knife = self.world.best.get(KNIFE)
                if (self.bag[PICK] and not self.life[KNIFE] and knife and not knife[0]
                        and knife[1] <= self.level and self.world.cut[FIBER] > self.world.sources[FIBER][1][FIBER]):
                    self.tool(KNIFE,0)
                for item,n in limit['goals'].items():
                    if item == 'tame':
                        self.tame()
                    elif item in (A+'working_station',A+'armoury',FORGE):
                        self.place(item)
                    else:
                        self.take(item,n)
                        self.bag[item] += n
            except Stuck as error:
                reason = str(error)
            prior = len(self.placed-set(limit['goals'])-{FIRE})
            elapsed = sum(self.time.values())/60
            target = next(iter(limit['goals']))
            if target in self.placed_at:
                elapsed, prior, held = self.placed_at[target]
            else:
                held = self.level
            broken = bool(reason) or elapsed > limit['minutes'] or prior > limit.get('benches',math.inf)
            failed |= broken
            spent = ', '.join(f'{k} {v}' for k,v in (self.raw-raw).items()) or '-'
            delay = (self.time-before).most_common(1)
            print('FAIL' if broken else 'PASS',title,'|','-' if reason else f'{elapsed:.2f}',
                  '|',prior,'|',f'{self.required}/{held}','|',spent,'|',reason or (delay[0][0] if delay else '-'))
        print('Gates above earned level on arrival:',', '.join(sorted(self.gates)) or 'none')
        print('Hunts:',self.kills,'Tech:',', '.join(sorted(self.earned)))
        return failed


def self_test(world):
    for fault,item,expected in [('no pickaxe recipe',PICK,'rock_pickaxe'),
                                ('no fiber from grass',AXE,'plant_fiber'),
                                ('gate raised 20',PICK,'level'),
                                ('pickaxe behind forge',PICK,'cycle'),
                                ('logs for first axe',AXE,'cycle'),
                                ('no loose rocks',AXE,'rock')]:
        clone = copy(world)
        clone.sources = world.sources.copy()
        clone.recipes = world.recipes.copy()
        clone.recipes[item] = deepcopy(world.recipes[item])
        if fault.startswith('no pick'):
            del clone.recipes[PICK]
        elif fault.startswith('no fiber'):
            clone.sources.pop(A+'plant_fiber')
        elif fault.startswith('no loose'):
            clone.sources.pop(A+'rock')
        else:
            for r in clone.recipes[item]:
                if item == AXE:
                    r[2][M+'oak_log'] = 1
                elif expected == 'level':
                    r[1] += 20
                else:
                    r[0] = FORGE
        clone.resolve()
        p = Player(clone,1)
        p.required = 0
        p.deadline = 60*load(BUDGET)["Rock Pickaxe"]["minutes"]
        try:
            p.take(item)
            detail = ' '.join(sorted(p.gates))
            if FORGE in p.placed:
                detail += ' forge'
                expected = 'forge'
        except Stuck as error:
            detail = str(error)
        if expected not in detail or (expected == 'level' and p.required < 20):
            raise SystemExit(f'UNDETECTED {fault}: {detail}')
        print('Caught',fault,'-',detail)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--ref')
    parser.add_argument('--self-test',action='store_true')
    args = parser.parse_args()
    world = World(snapshot(args.ref))
    if args.self_test:
        self_test(world)
        return 0
    print('Estimated loose rocks/chunk:',round(world.density,2),
          'fiber per grass (hand, knife):',world.sources.get(FIBER,('',Counter()))[1][FIBER],world.cut[FIBER])
    budgets = load(BUDGET)
    route = Player(world,1)
    solo = route.run(budgets)
    Player(world,2).run(budgets)
    print('\nUnreachable in modeled sources (grouped by first blocker)')
    groups = defaultdict(list)
    for item in sorted(set(world.recipes)-world.rank.keys()):
        groups[world.reason(item)].append(short(item))
    for cause,items in groups.items():
        print(cause,':',', '.join(items))
    print('Gates above final solo level (lowest available recipe)')
    gates = defaultdict(list)
    for item,recipes in world.recipes.items():
        if item in world.rank and item not in world.sources:
            level = min(r[1] for r in recipes if all(i in world.rank for i in [r[0], *r[2]]))
            if level > route.level:
                gates[level].append(short(item))
    for level in sorted(gates):
        print(level, ':', ', '.join(sorted(gates[level])))
    print('Unshipped bench only')
    for bench,items in world.absent.items():
        only = items-world.recipes.keys()-world.sources.keys()
        if only:
            print(bench,':',', '.join(sorted(map(short,only))))
    print('Tools needed for their own materials')
    for tool in sorted({v[3] for v in world.sources.values() if v[3]}):
        if tool not in world.rank and 'cycle' in world.reason(tool):
            print(world.reason(tool))
    return int(solo)


if __name__ == '__main__':
    raise SystemExit(main())
