"""Extend the existing allowlist only with authorized public lineage and role aliases."""
def extend_public_projection(contract):
    fields=contract['fields']
    for name in ('publicationProfile','engineVersion','sourceHash'):
        if name not in fields['cards[].event']:
            fields['cards[].event'].append(name)
    path='cards[].races[].quickHits'
    if 'huevazo' not in fields[path]:
        fields[path].append('huevazo')
    fields[path+'.huevazo']=fields[path+'.longshot'][:]
    return contract
