#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
SuperCalculator v2.0 三学科算法数值自检
纯 Python 等价实现，用于在无 Android/Kotlin 工具链时校验公式与期望值。
Kotlin 源码中的 MathLab / ChemLab / PhysicsLab 与本文件逐项对应。
运行: python3 tools/verify_algorithms.py
"""
import math

PASS = 0
FAIL = 0

def check(name, got, want, tol=1e-6):
    global PASS, FAIL
    ok = abs(got - want) <= tol if isinstance(want, (int, float)) else got == want
    if ok:
        PASS += 1
        print(f"  PASS  {name:<46} = {got}")
    else:
        FAIL += 1
        print(f"  FAIL  {name:<46} got={got} want={want}")

# ============================== 数学 ==============================
print("\n[数学] 复数")
def c_mul(a, b):
    return (a[0]*b[0] - a[1]*b[1], a[0]*b[1] + a[1]*b[0])
def c_abs(a):
    return math.hypot(a[0], a[1])
check("(3+4i)(1-2i) 实部", c_mul((3,4),(1,-2))[0], 11)
check("(3+4i)(1-2i) 虚部", c_mul((3,4),(1,-2))[1], -2)
check("|3+4i|", c_abs((3,4)), 5)

print("\n[数学] 矩阵与线性方程组")
def det(m):
    n = len(m)
    if n == 1: return m[0][0]
    if n == 2: return m[0][0]*m[1][1] - m[0][1]*m[1][0]
    return sum((-1)**j * m[0][j] * det([row[:j]+row[j+1:] for row in m[1:]]) for j in range(n))
def solve_linear(A, b):
    n = len(A)
    M = [list(map(float, A[i])) + [float(b[i])] for i in range(n)]
    for c in range(n):
        p = max(range(c, n), key=lambda r: abs(M[r][c]))
        if abs(M[p][c]) < 1e-12: return None
        M[c], M[p] = M[p], M[c]
        piv = M[c][c]
        M[c] = [v / piv for v in M[c]]
        for r in range(n):
            if r != c:
                f = M[r][c]
                M[r] = [M[r][k] - f*M[c][k] for k in range(n+1)]
    return [M[i][n] for i in range(n)]
check("det[[1,2],[3,4]]", det([[1,2],[3,4]]), -2)
check("det 3x3 [[2,-1,0],[-1,2,-1],[0,-1,2]]", det([[2,-1,0],[-1,2,-1],[0,-1,2]]), 4)
x = solve_linear([[2,1],[1,3]], [5,10])
check("2x+y=5, x+3y=10 -> x", x[0], 1.0)
check("2x+y=5, x+3y=10 -> y", x[1], 3.0)

print("\n[数学] 微积分数值工具（复用表达式求值）")
def simpson(f, a, b, n=1000):
    if n % 2: n += 1
    h = (b-a)/n
    s = f(a) + f(b)
    for i in range(1, n):
        s += (4 if i % 2 else 2) * f(a + i*h)
    return s * h / 3
def deriv(f, x, h=1e-5):
    return (f(x+h) - f(x-h)) / (2*h)
def bisect(f, lo, hi, tol=1e-10):
    flo = f(lo)
    for _ in range(200):
        mid = (lo+hi)/2
        fm = f(mid)
        if abs(fm) < tol or (hi-lo)/2 < tol: return mid
        if flo*fm < 0: hi = mid
        else: lo, flo = mid, fm
    return (lo+hi)/2
check("∫0^π sin x dx", simpson(math.sin, 0, math.pi), 2.0, 1e-8)
check("d(x^2)/dx @3", deriv(lambda t: t*t, 3), 6.0, 1e-6)
check("二分法 x^2-2=0 @[0,2]", bisect(lambda t: t*t-2, 0, 2), math.sqrt(2), 1e-8)

print("\n[数学] 数论 / 组合 / 统计")
def gcd(a,b):
    while b: a,b = b,a%b
    return a
def modpow(a,e,m):
    r=1
    a%=m
    while e:
        if e&1: r=r*a%m
        a=a*a%m; e>>=1
    return r
def comb(n,k):
    k=min(k,n-k); r=1
    for i in range(1,k+1): r=r*(n-k+i)//i
    return r
def factor(n):
    out={}
    d=2
    while d*d<=n:
        while n%d==0: out[d]=out.get(d,0)+1; n//=d
        d+=1
    if n>1: out[n]=out.get(n,0)+1
    return out
def linreg(pts):
    n=len(pts); sx=sum(p[0] for p in pts); sy=sum(p[1] for p in pts)
    sxx=sum(p[0]**2 for p in pts); sxy=sum(p[0]*p[1] for p in pts)
    den=n*sxx-sx*sx
    slope=(n*sxy-sx*sy)/den
    return slope, (sy-slope*sx)/n
check("gcd(48,18)", gcd(48,18), 6)
check("lcm(48,18)", 48*18//gcd(48,18), 144)
check("modpow(2,10,1000)", modpow(2,10,1000), 24)
check("C(10,3)", comb(10,3), 120)
check("质因数 360 -> 2^3", factor(360).get(2), 3)
check("质因数 360 -> 3^2", factor(360).get(3), 2)
s,i = linreg([(0,1),(1,3),(2,5),(3,7)])
check("线性回归斜率 y=2x+1", s, 2.0)
check("线性回归截距 y=2x+1", i, 1.0)

# ============================== 化学 ==============================
print("\n[化学] 摩尔质量与定量")
AW = {"H":1.008,"C":12.011,"N":14.007,"O":15.999,"Na":22.990,"Mg":24.305,
      "Al":26.982,"S":32.06,"Cl":35.45,"K":39.098,"Ca":40.078,"Fe":55.845,
      "Cu":63.546,"Zn":65.38,"Ag":107.868,"Ba":137.327,"Pb":207.2}
def parse_formula(f):
    counts={}; i=0; stack=[counts]
    while i < len(f):
        c=f[i]
        if c.isupper():
            e=c; i+=1
            if i<len(f) and f[i].islower(): e+=f[i]; i+=1
            num=""
            while i<len(f) and f[i].isdigit(): num+=f[i]; i+=1
            stack[-1][e]=stack[-1].get(e,0)+(int(num) if num else 1)
        elif c=="(":
            i+=1; stack.append({})
        elif c==")":
            i+=1; num=""
            while i<len(f) and f[i].isdigit(): num+=f[i]; i+=1
            mult=int(num) if num else 1
            g=stack.pop()
            for k,v in g.items(): stack[-1][k]=stack[-1].get(k,0)+v*mult
        else: i+=1
    return counts
def molar_mass(f):
    return sum(AW[e]*n for e,n in parse_formula(f).items())
NA = 6.02214076e23
VM_STP = 22.414   # L/mol, 0℃ 101.325kPa
check("M(H2O)", molar_mass("H2O"), 18.015, 1e-3)
check("M(Ca(OH)2)", molar_mass("Ca(OH)2"), 74.093, 1e-2)
check("M(C6H12O6)", molar_mass("C6H12O6"), 180.156, 1e-2)
check("n(36.03g H2O)", 36.03/molar_mass("H2O"), 2.0, 1e-2)
check("N(2mol) /1e23", 2*NA/1e23, 12.04428152, 1e-3)
check("V_STP(2mol)", 2*VM_STP, 44.828, 1e-3)

print("\n[化学] 限量试剂 / 产率 / 溶液 / pH / 气体")
# 2H2 + O2 -> 2H2O, 系数 [2,1,2]; 投料 n=[4,3]
coef=[2,1,2]; feed=[4.0,3.0]
extent=min(feed[0]/coef[0], feed[1]/coef[1])
check("限量试剂反应进度 ξ", extent, 2.0)
check("理论产水 n(H2O)", extent*coef[2], 4.0)
check("实际产量@85%", extent*coef[2]*0.85, 3.4)
check("C2 = C1V1/V2", 0.5*0.25/1.0, 0.125)
check("pH([H+]=1e-3)", -math.log10(1e-3), 3.0)
check("[H+](pH=3)", 10**-3, 1e-3, 1e-15)
check("pOH(pH=3)", 14-3, 11)
R = 8.314462618
check("PV=nRT -> P(Pa) @1mol/22.414L/273.15K", 1*R*273.15/(22.414e-3), 101325.0, 50)
check("PV=nRT -> n @101325Pa/22.414L/273.15K", 101325*22.414e-3/(R*273.15), 1.0, 1e-3)
# 弱酸 HA: [H+] ≈ sqrt(Ka*C)
Ka=1.8e-5; C=0.1
check("弱酸 [H+]≈sqrt(Ka*C)", math.sqrt(Ka*C), 1.341640786e-3, 1e-9)
check("弱酸 pH", -math.log10(math.sqrt(Ka*C)), 2.872, 1e-3)

# ============================== 物理 ==============================
print("\n[物理] 常量 / 运动学 / 力学")
g=9.80665; G=6.67430e-11; k_e=8.9875517923e9; c_light=299792458.0
eV=1.602176634e-19
check("1 km/h -> m/s", 1000/3600, 0.2777778, 1e-6)
check("1 eV -> J", eV, 1.602176634e-19, 1e-30)
v0,a,t=2.0,3.0,4.0
check("v=v0+at", v0+a*t, 14.0)
check("s=v0t+at²/2", v0*t+0.5*a*t*t, 32.0)
check("v²=v0²+2as", v0*v0+2*a*32.0, 196.0)
check("自由落体 h(3s)", 0.5*g*9, 44.129925, 1e-5)
th=math.radians(45); V0=20.0
T_cross = 2*V0*math.sin(th)/g
check("抛体射程 R=v0²sin2θ/g (交叉验证 T·vx)", V0*V0*math.sin(2*th)/g, T_cross*V0*math.cos(th), 1e-9)
check("抛体最高点 H", (V0*math.sin(th))**2/(2*g), 10.1971621298, 1e-6)
check("抛体飞行时间 T", T_cross, 2.8841929963, 1e-6)
check("F=ma", 2.0*3.0, 6.0)
check("动能 0.5mv²", 0.5*2.0*9.0, 9.0)
check("重力势能 mgh", 2.0*g*5.0, 98.0665, 1e-4)
check("功 W=Fs·cosθ", 10*5*math.cos(math.radians(60)), 25.0)
# 完全弹性碰撞 1D: m1=2,u1=3; m2=1,u2=0
m1,m2,u1,u2=2.0,1.0,3.0,0.0
v1=((m1-m2)*u1+2*m2*u2)/(m1+m2)
v2=((m2-m1)*u2+2*m1*u1)/(m1+m2)
check("弹性碰撞 v1", v1, 1.0)
check("弹性碰撞 v2", v2, 4.0)
check("单摆 T=2π√(L/g), L=1", 2*math.pi*math.sqrt(1.0/g), 2.0064, 1e-3)
check("第一宇宙速度 √(GM/R)", math.sqrt(G*5.9722e24/6.371e6), 7909.6, 5.0)

print("\n[物理] 电磁 / 热 / 波 / 光")
check("欧姆 V=IR", 2.0*0.3, 0.6)
check("串联 R", 10+20+30, 60)
check("并联 R", 1/(1/10+1/20), 6.6666667, 1e-6)
check("电功率 P=VI", 12.0*2.0, 24.0)
check("库仑 F=kq1q2/r²", k_e*1e-6*2e-6/0.3**2, 0.1997, 1e-3)
check("Q=cmΔT (水1kg升温10K)", 4186*1*10, 41860)
check("v=λf", 0.5*680, 340.0)
check("折射 sinθ2=n1/n2·sinθ1", math.degrees(math.asin(1.0/1.5*math.sin(math.radians(30)))), 19.4712, 1e-3)
check("透镜 1/f=1/u+1/v -> v", 1/(1/10.0-1/30.0), 15.0)
check("理想气体 n=PV/RT", 101325*0.022414/(R*273.15), 1.0, 1e-3)
check("万有引力 F=Gm1m2/r²", G*1000*1000/1**2, 6.6743e-5, 1e-15)

print(f"\n{'='*62}\n结果: {PASS} PASS / {FAIL} FAIL\n{'='*62}")
raise SystemExit(1 if FAIL else 0)
