using System;
using System.Collections.Generic;
using System.Linq;
using System.Runtime.InteropServices.JavaScript;
using System.Text.Json;
using XCity;

public static partial class BrowserCity
{
    static CitySimulation city;
    static readonly JsonSerializerOptions json = new() { IncludeFields = true, MaxDepth = 64 };
    public static void Main() { }
    static CitySimulation Current => city ?? throw new InvalidOperationException("Create a city first.");

    [JSExport] public static string New(int style, int seed, bool sandbox)
    {
        if (style < 0 || style > 2) throw new ArgumentOutOfRangeException(nameof(style));
        WorldTerrain.Use(new MapSpec((MapStyle)style, seed));
        city = new CitySimulation(unchecked((uint)seed)) { Sandbox = sandbox };
        return Start();
    }
    [JSExport] public static string Start() => JsonSerializer.Serialize(new { x = WorldTerrain.Start.X, z = WorldTerrain.Start.Z, size = CitySimulation.GridSize }, json);
    [JSExport] public static string Catalog() => JsonSerializer.Serialize(Enum.GetValues<BuildingModel>().Where(m => m != BuildingModel.Default).Select(m => {
        var b = BuildingCatalog.Get(m);
        return new { model=(int)m, type=(int)b.Type, name=b.Name, cost=b.Cost, unlock=BuildingCatalog.UnlockPopulation(m) };
    }).Where(b => b.type != 0), json);
    [JSExport] public static string Stats() => JsonSerializer.Serialize(new {
        money=Current.Money, population=Current.Population, tick=Current.TickCount, net=Current.LastNetIncome,
        jobs=Current.Jobs, happiness=Current.AverageHappiness, employment=Current.EmploymentPercent,
        demand=new[]{Current.ResidentialDemand,Current.CommercialDemand,Current.IndustrialDemand},
        loan=Current.LoanBalance, bankruptcy=Current.IsBankrupt, budget=Current.LastBudget,
        taxes=Enum.GetValues<TaxZone>().Select(z=>Current.GetTaxRate(z)).ToArray()
    },json);
    [JSExport] public static string View(int centerX,int centerZ,int radius)
    {
        radius=Math.Clamp(radius,8,40);
        var data=new List<float[]>();
        for(int x=Math.Max(0,centerX-radius);x<=Math.Min(511,centerX+radius);x++)
        for(int z=Math.Max(0,centerZ-radius);z<=Math.Min(511,centerZ+radius);z++)
        {
            var c=Current.GetCell(x,z);
            data.Add(new float[]{x,z,WorldTerrain.IsLand(x,z)?1:0,WorldTerrain.SurfaceY(x,z),
                (int)c.Type,(int)c.Model,c.Level,c.Height,(int)c.RoadType,
                WorldTerrain.CornerY(x,z),WorldTerrain.CornerY(x+1,z),WorldTerrain.CornerY(x,z+1),WorldTerrain.CornerY(x+1,z+1)});
        }
        return JsonSerializer.Serialize(data,json);
    }
    [JSExport] public static bool Build(int x,int z,int type,int model)
    {
        if(x<0||z<0||x>=512||z>=512||!Enum.IsDefined((CellType)type)||!Enum.IsDefined((BuildingModel)model)) return false;
        return Current.TrySetCell(x,z,(CellType)type,(BuildingModel)model);
    }
    [JSExport] public static bool Road(int x,int z,int bx,int bz,int type)
    {
        if(new[]{x,z,bx,bz}.Any(v=>v<0||v>=512)||type<0||type>3)return false;
        var points=new List<(int X,int Z)>{(x,z)};
        while(x!=bx){x+=Math.Sign(bx-x);points.Add((x,z));}
        while(z!=bz){z+=Math.Sign(bz-z);points.Add((x,z));}
        return Current.TryBuildRoad(points,(RoadType)type);
    }
    [JSExport] public static bool Terraform(int x,int z,int tool) =>
        x>=0&&z>=0&&x<512&&z<512&&tool>=0&&tool<=2&&Current.TryTerraform(new[]{(x,z)},(TerrainTool)tool);
    [JSExport] public static void Tax(int zone,int rate) { if(zone>=0&&zone<3)Current.SetTaxRate((TaxZone)zone,rate); }
    [JSExport] public static bool Loan()=>Current.TryTakeLoan();
    [JSExport] public static bool Undo()=>Current.TryUndoBuild();
    [JSExport] public static void Tick()=>Current.Tick();
    [JSExport] public static string Save()=>JsonSerializer.Serialize(Current.CreateSnapshot(),json);
    [JSExport] public static bool Load(string text)
    {
        try {
            if(string.IsNullOrEmpty(text)||text.Length>16_000_000)return false;
            var snapshot=JsonSerializer.Deserialize<CitySnapshot>(text,json);
            if(snapshot==null||!CitySimulation.TryRestore(snapshot,out var restored)) {city?.ActivateTerrain();return false;}
            city=restored;return true;
        } catch(ArgumentException) {city?.ActivateTerrain();return false;}
          catch(JsonException) {city?.ActivateTerrain();return false;}
    }
}
