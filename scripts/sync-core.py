from pathlib import Path
import xml.etree.ElementTree as ET
from xml.sax.saxutils import escape
root=Path(__file__).resolve().parents[1]
project=root/'upstream/Tests/XCity.Simulation.Tests/XCity.Simulation.Tests.csproj'
items=[]
for node in ET.parse(project).findall('.//Compile'):
    p=(project.parent/node.attrib['Include']).resolve()
    if not p.is_relative_to(root/'upstream/Assets/Scripts') or not p.is_file():
        raise RuntimeError(f'Unexpected core source: {p}')
    items.append('    <Compile Include="../upstream/Assets/Scripts/'+escape(p.name)+'" />')
assert len(items)>20 and len(set(items))==len(items)
(root/'web/Core.generated.props').write_text('<Project>\n  <ItemGroup>\n'+'\n'.join(items)+'\n  </ItemGroup>\n</Project>\n')
print(f'Using {len(items)} original simulation files')
