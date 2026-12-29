"""Assemble l'écran : web/* -> app/src/main/assets/index.html"""
import os
d=os.path.dirname(os.path.abspath(__file__));L=lambda f:open(f'{d}/{f}',encoding='utf-8').read()
h=L('tete.html').replace('/*POLICES*/',L('polices.css'))+L('images.js')+L('corps.js').replace('/*APPLI*/',L('appli.js'))+'}\n</script></body></html>\n'
open(f'{d}/../app/src/main/assets/index.html','w',encoding='utf-8').write(h);print(len(h))
